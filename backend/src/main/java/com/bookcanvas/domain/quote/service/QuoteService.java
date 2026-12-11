package com.bookcanvas.domain.quote.service;

import com.bookcanvas.domain.book.entity.Book;
import com.bookcanvas.domain.book.service.BookFinder;
import com.bookcanvas.domain.moderation.QuoteReportRepository;
import com.bookcanvas.domain.quote.dto.CommentDto;
import com.bookcanvas.domain.quote.dto.QuoteHistoryResponse;
import com.bookcanvas.domain.quote.dto.QuoteRequestDto;
import com.bookcanvas.domain.quote.dto.QuoteResponse;
import com.bookcanvas.domain.quote.dto.QuoteSearchType;
import com.bookcanvas.domain.quote.entity.Quote;
import com.bookcanvas.domain.quote.entity.QuoteBookmark;
import com.bookcanvas.domain.quote.entity.QuoteComment;
import com.bookcanvas.domain.quote.entity.QuoteLike;
import com.bookcanvas.domain.quote.entity.QuoteTagMap;
import com.bookcanvas.domain.quote.repository.QuoteBookmarkRepository;
import com.bookcanvas.domain.quote.repository.QuoteCommentRepository;
import com.bookcanvas.domain.quote.repository.QuoteLikeRepository;
import com.bookcanvas.domain.quote.repository.QuoteRepository;
import com.bookcanvas.domain.tag.entity.Tag;
import com.bookcanvas.domain.tag.repository.TagRepository;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import com.bookcanvas.global.common.dto.PageResponse;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import com.bookcanvas.domain.notification.NotificationType;
import com.bookcanvas.domain.notification.QuoteActivityEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.bookcanvas.domain.moderation.UserBlockRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 커뮤니티 피드: 구절(글) 작성·조회·수정·삭제, 좋아요, 댓글
 *
 * <p><b>피드 조회 시 발행되는 쿼리 (페이지 크기와 무관하게 고정):</b>
 * <pre>
 *   1. 구절 + 작성자 + 도서 (fetch join, LIMIT)   2. 전체 건수
 *   3. 태그 매핑 IN 쿼리 (@BatchSize)            4. 좋아요 수 GROUP BY
 *   5. 댓글 수 GROUP BY                          6. 내가 좋아요한 글 · 저장한 글 (로그인 시)
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuoteService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    /** 내 글이 받은 좋아요 1개당 포인트 */
    public static final int LIKE_REWARD_POINT = 1;

    private final QuoteRepository quoteRepository;
    private final QuoteLikeRepository quoteLikeRepository;
    private final QuoteBookmarkRepository quoteBookmarkRepository;
    private final QuoteCommentRepository quoteCommentRepository;
    private final QuoteReportRepository quoteReportRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;
    private final BookFinder bookFinder;
    private final UserBlockRepository userBlockRepository;
    /** 좋아요 · 저장 · 댓글 알림 — 커밋 뒤 NotificationService 가 받는다 */
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 공개 피드 조회
     *
     * @param currentUserId 로그인 사용자 (비로그인이면 null) — liked / mine 계산용
     * @param tagIds        태그 필터 (비어 있으면 전체)
     * @param searchType    검색 기준 BOOK_TITLE(기본) · AUTHOR · USER — 모르는 값이면 400
     * @param keyword       검색어 (앞뒤 공백 제거, 비어 있으면 평소 피드)
     *
     * <p>검색어가 있으면 고른 기준에 대소문자 구분 없이 부분 일치하는 글만 보여 주고,
     * 상황 태그를 함께 골랐다면 그 태그 조건도 AND 로 걸어요.
     */
    public PageResponse<QuoteResponse> getFeed(Long currentUserId, List<Long> tagIds, String searchType, String keyword,
                                               Pageable pageable) {
        QuoteSearchType type = QuoteSearchType.from(searchType); // 검색어가 없어도 잘못된 기준은 400
        String trimmed = keyword == null ? "" : keyword.trim();
        boolean hasTags = tagIds != null && !tagIds.isEmpty();
        if (hasTags) validateTagIds(tagIds);

        Page<Quote> page;
        if (!trimmed.isEmpty()) {
            page = quoteRepository.search(currentUserId, type.name(), likePattern(trimmed),
                    !hasTags, hasTags ? tagIds : List.of(-1L), pageable);
        } else if (!hasTags) {
            page = quoteRepository.findPublicFeed(currentUserId, pageable);
        } else {
            page = quoteRepository.findByTagIds(currentUserId, tagIds, pageable);
        }

        Map<Long, QuoteResponse> byId = toResponseMap(page.getContent(), currentUserId);
        return PageResponse.from(page.map(q -> byId.get(q.getId())));
    }

    /** "아몬드" → "%아몬드%" (소문자로, %·_·! 는 글자 그대로 찾도록 ! 로 이스케이프) */
    private static String likePattern(String keyword) {
        String escaped = keyword.toLowerCase(java.util.Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    /**
     * 글 하나 (알림을 눌러 피드에 없는 글을 열 때). 지워졌거나 차단한 사람의 글이면 404 QUOTE_NOT_FOUND.
     */
    public QuoteResponse getOne(Long currentUserId, Long quoteId) {
        Quote quote = getQuote(quoteId);
        if (currentUserId != null && userBlockRepository.existsByBlockerIdAndBlockedId(currentUserId, quote.getUser().getId())) {
            throw new BusinessException(ErrorCode.QUOTE_NOT_FOUND);
        }
        return toResponseMap(List.of(quote), currentUserId).get(quoteId);
    }

    /**
     * 구절 목록을 응답으로 바꾼다 (좋아요 수 · 댓글 수 · 내가 누른 상태를 목록 크기와 무관한 고정 쿼리로 조회)
     */
    private Map<Long, QuoteResponse> toResponseMap(List<Quote> quotes, Long currentUserId) {
        List<Long> ids = quotes.stream().map(Quote::getId).toList();
        if (ids.isEmpty()) return Map.of();

        Map<Long, Long> likeCounts = toCountMap(quoteLikeRepository.countGroupByQuoteIds(ids));
        Map<Long, Long> commentCounts = toCountMap(quoteCommentRepository.countGroupByQuoteIds(ids, currentUserId));
        Set<Long> likedIds = currentUserId == null ? Set.of() : new HashSet<>(quoteLikeRepository.findLikedQuoteIds(currentUserId, ids));
        Set<Long> bookmarkedIds = currentUserId == null ? Set.of() : new HashSet<>(quoteBookmarkRepository.findBookmarkedQuoteIds(currentUserId, ids));

        return quotes.stream().collect(Collectors.toMap(Quote::getId, q -> QuoteResponse.of(
                q,
                likeCounts.getOrDefault(q.getId(), 0L),
                commentCounts.getOrDefault(q.getId(), 0L),
                likedIds.contains(q.getId()),
                bookmarkedIds.contains(q.getId()),
                currentUserId)));
    }

    // ── 내 활동 (프로필: 내가 올린 글 · 좋아요 · 저장한 문장) ──

    /**
     * 한 사람이 쓴 공개 글 — 최신순, 피드와 같은 모양 (보는 사람 기준 liked · bookmarked · mine).
     * 차단 여부는 부르는 쪽(UserProfileService)이 먼저 확인한다.
     */
    public PageResponse<QuoteResponse> getPublicQuotesOf(Long authorId, Long viewerId, Pageable pageable) {
        Page<Quote> page = quoteRepository.findPublicByAuthor(authorId, viewerId, pageable);
        Map<Long, QuoteResponse> byId = toResponseMap(page.getContent(), viewerId);
        return PageResponse.from(page.map(q -> byId.get(q.getId())));
    }

    /** 내가 올린 글 — 최신순. 피드와 같은 모양(좋아요 수 · 댓글 수 · 내가 누른 상태)으로 돌려준다 */
    public PageResponse<QuoteResponse> getMyQuotes(Long userId, Pageable pageable) {
        Page<Quote> page = quoteRepository.findMine(userId, pageable);
        Map<Long, QuoteResponse> byId = toResponseMap(page.getContent(), userId);
        return PageResponse.from(page.map(q -> byId.get(q.getId())));
    }

    /** 내가 좋아요한 문장 — 최근에 누른 순 */
    public PageResponse<QuoteHistoryResponse> getLikedHistory(Long userId, Pageable pageable) {
        Page<QuoteLike> page = quoteLikeRepository.findMyLikes(userId, pageable);
        return toHistoryPage(userId, pageable, page.getTotalElements(),
                page.getContent().stream().map(QuoteLike::getQuote).toList(),
                page.getContent().stream().map(QuoteLike::getCreatedAt).toList());
    }

    /** 내가 저장(북마크)한 문장 — 최근에 저장한 순 */
    public PageResponse<QuoteHistoryResponse> getBookmarkedHistory(Long userId, Pageable pageable) {
        Page<QuoteBookmark> page = quoteBookmarkRepository.findMyBookmarks(userId, pageable);
        return toHistoryPage(userId, pageable, page.getTotalElements(),
                page.getContent().stream().map(QuoteBookmark::getQuote).toList(),
                page.getContent().stream().map(QuoteBookmark::getCreatedAt).toList());
    }

    private PageResponse<QuoteHistoryResponse> toHistoryPage(
            Long userId, Pageable pageable, long total, List<Quote> quotes, List<LocalDateTime> actedAt
    ) {
        Map<Long, QuoteResponse> byId = toResponseMap(quotes, userId);
        List<QuoteHistoryResponse> items = IntStream.range(0, quotes.size())
                .mapToObj(i -> new QuoteHistoryResponse(byId.get(quotes.get(i).getId()), actedAt.get(i)))
                .toList();
        return PageResponse.from(new PageImpl<>(items, pageable, total));
    }

    @Transactional
    public QuoteResponse create(Long userId, QuoteRequestDto request) {
        User user = getUser(userId);
        Tag tag = getTagByName(request.tagName());
        Book book = bookFinder.findOrCreate(request.bookTitle(), request.author());

        Quote quote = Quote.builder()
                .content(request.content())
                .isPublic(true)
                .user(user)
                .book(book)
                .build();
        QuoteTagMap.of(quote, tag);
        quoteRepository.saveAndFlush(quote);

        log.info("[Quote] 작성 - userId={}, quoteId={}", userId, quote.getId());
        return QuoteResponse.of(quote, 0, 0, false, false, userId);
    }

    @Transactional
    public QuoteResponse update(Long userId, Long quoteId, QuoteRequestDto request) {
        Quote quote = getOwnedQuote(userId, quoteId);
        Tag tag = getTagByName(request.tagName());
        Book book = bookFinder.findOrCreate(request.bookTitle(), request.author());

        quote.updateContent(request.content(), quote.getMemo(), quote.getPageNumber());
        quote.changeBook(book);
        quote.replaceTag(tag);
        quote.markEdited(LocalDateTime.now(KST));
        quoteRepository.flush();

        return QuoteResponse.of(
                quote,
                quoteLikeRepository.countByQuoteId(quoteId),
                toCountMap(quoteCommentRepository.countGroupByQuoteIds(List.of(quoteId), userId)).getOrDefault(quoteId, 0L),
                quoteLikeRepository.existsByUserIdAndQuoteId(userId, quoteId),
                quoteBookmarkRepository.existsByUserIdAndQuoteId(userId, quoteId),
                userId);
    }

    @Transactional
    public void delete(Long userId, Long quoteId) {
        Quote quote = getOwnedQuote(userId, quoteId);
        // 좋아요·댓글·신고는 Quote 와 양방향 관계가 없으므로 먼저 지운다 (FK 제약)
        quoteLikeRepository.deleteAllByQuoteId(quoteId);
        quoteBookmarkRepository.deleteAllByQuoteId(quoteId);
        quoteCommentRepository.deleteAllByQuoteId(quoteId);
        quoteReportRepository.deleteAllByQuoteId(quoteId);
        quoteRepository.delete(quote);
        log.info("[Quote] 삭제 - userId={}, quoteId={}", userId, quoteId);
    }

    // ── 좋아요 (같은 요청을 여러 번 보내도 결과가 같도록 멱등하게) ──

    @Transactional
    public CommentDto.LikeResponse like(Long userId, Long quoteId) {
        Quote quote = getQuote(quoteId);
        if (!quoteLikeRepository.existsByUserIdAndQuoteId(userId, quoteId)) {
            try {
                quoteLikeRepository.saveAndFlush(new QuoteLike(getUser(userId), quote));
                rewardAuthorForLike(userId, quote, true);
                eventPublisher.publishEvent(new QuoteActivityEvent(NotificationType.LIKE, userId, quoteId, null));
            } catch (DataIntegrityViolationException e) {
                // 더블 탭으로 동시에 두 번 들어온 경우 — 이미 좋아요 상태이므로 무시
                log.debug("[Quote] 좋아요 중복 요청 무시 - userId={}, quoteId={}", userId, quoteId);
            }
        }
        return new CommentDto.LikeResponse(quoteId, true, quoteLikeRepository.countByQuoteId(quoteId));
    }

    @Transactional
    public CommentDto.LikeResponse unlike(Long userId, Long quoteId) {
        Quote quote = getQuote(quoteId);
        if (quoteLikeRepository.deleteByUserIdAndQuoteId(userId, quoteId) > 0) {
            rewardAuthorForLike(userId, quote, false);
        }
        return new CommentDto.LikeResponse(quoteId, false, quoteLikeRepository.countByQuoteId(quoteId));
    }

    /**
     * 좋아요 1개 = 글쓴이 1포인트. 취소하면 다시 1포인트를 회수한다(누르고 취소하기를 반복해 포인트를 모으지 못하게).
     * 내 글에 내가 누른 좋아요는 포인트가 없다.
     */
    private void rewardAuthorForLike(Long likerId, Quote quote, boolean liked) {
        User author = quote.getUser();
        if (author == null || author.getId().equals(likerId)) return;
        if (liked) {
            author.addRewardPoint(LIKE_REWARD_POINT);
        } else {
            author.revokeRewardPoint(LIKE_REWARD_POINT);
        }
    }

    // ── 북마크(저장) — 좋아요와 마찬가지로 멱등하게 ──

    @Transactional
    public CommentDto.BookmarkResponse bookmark(Long userId, Long quoteId) {
        Quote quote = getQuote(quoteId);
        if (!quoteBookmarkRepository.existsByUserIdAndQuoteId(userId, quoteId)) {
            try {
                quoteBookmarkRepository.saveAndFlush(new QuoteBookmark(getUser(userId), quote));
                eventPublisher.publishEvent(new QuoteActivityEvent(NotificationType.BOOKMARK, userId, quoteId, null));
            } catch (DataIntegrityViolationException e) {
                log.debug("[Quote] 북마크 중복 요청 무시 - userId={}, quoteId={}", userId, quoteId);
            }
        }
        return new CommentDto.BookmarkResponse(quoteId, true);
    }

    @Transactional
    public CommentDto.BookmarkResponse unbookmark(Long userId, Long quoteId) {
        getQuote(quoteId);
        quoteBookmarkRepository.deleteByUserIdAndQuoteId(userId, quoteId);
        return new CommentDto.BookmarkResponse(quoteId, false);
    }

    // ── 댓글 ──

    public List<CommentDto.Response> getComments(Long currentUserId, Long quoteId) {
        getQuote(quoteId);
        return quoteCommentRepository.findByQuoteIdWithUser(quoteId, currentUserId).stream()
                .map(c -> CommentDto.Response.of(c, currentUserId))
                .toList();
    }

    @Transactional
    public CommentDto.Response addComment(Long userId, Long quoteId, CommentDto.Request request) {
        QuoteComment comment = new QuoteComment(getUser(userId), getQuote(quoteId), request.content());
        quoteCommentRepository.saveAndFlush(comment);
        eventPublisher.publishEvent(new QuoteActivityEvent(NotificationType.COMMENT, userId, quoteId, request.content()));
        return CommentDto.Response.of(comment, userId);
    }

    // =========================================================================

    private User getUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    private Quote getQuote(Long quoteId) {
        return quoteRepository.findById(quoteId).orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
    }

    private Quote getOwnedQuote(Long userId, Long quoteId) {
        Quote quote = getQuote(quoteId);
        if (!quote.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.QUOTE_FORBIDDEN);
        }
        return quote;
    }

    private Tag getTagByName(String name) {
        return tagRepository.findByName(name).orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TAG));
    }

    /** 존재하지 않는 태그 ID 가 섞여 있으면 클라이언트 버그를 빨리 알 수 있도록 400 */
    private void validateTagIds(List<Long> tagIds) {
        long existCount = tagRepository.countByIdIn(tagIds);
        if (existCount != tagIds.stream().distinct().count()) {
            throw new BusinessException(ErrorCode.INVALID_TAG);
        }
    }

    private static Map<Long, Long> toCountMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));
    }
}
