package com.bookcanvas.domain.user.profile;

import com.bookcanvas.domain.book.dto.BookshelfResponseDto;
import com.bookcanvas.domain.book.dto.ShelfBookResponseDto;
import com.bookcanvas.domain.book.entity.BookCompletion;
import com.bookcanvas.domain.book.entity.Bookshelf;
import com.bookcanvas.domain.book.repository.BookCompletionRepository;
import com.bookcanvas.domain.book.repository.BookshelfRepository;
import com.bookcanvas.domain.booktheme.BookThemeDto;
import com.bookcanvas.domain.moderation.UserBlockRepository;
import com.bookcanvas.domain.quote.dto.QuoteResponse;
import com.bookcanvas.domain.quote.repository.QuoteRepository;
import com.bookcanvas.domain.quote.service.QuoteService;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import com.bookcanvas.global.common.dto.PageResponse;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 다른 사람 프로필 보기 — 프로필 카드 · 공개 책장 · 남긴 글. 비로그인도 볼 수 있다(viewerId null).
 *
 * <p>차단: 내가 차단했거나 나를 차단한 사람의 프로필은 탈퇴한 사람처럼 404 로 숨긴다
 * (피드에서 차단한 사람의 글이 사라지는 것과 같은 정책).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserProfileService {

    private final UserRepository userRepository;
    private final UserBlockRepository userBlockRepository;
    private final BookCompletionRepository completionRepository;
    private final BookshelfRepository bookshelfRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteService quoteService;

    /** @throws BusinessException PROFILE_NOT_FOUND (없음 · 탈퇴 · 차단) */
    public UserProfileDto.Profile getProfile(Long viewerId, Long userId) {
        User user = visibleUser(viewerId, userId);
        BookThemeDto theme = user.getProfileBookTheme() == null ? null : BookThemeDto.from(user.getProfileBookTheme());
        return new UserProfileDto.Profile(
                user.getId(),
                user.getUsername(),
                user.getBio(),
                new UserProfileDto.Skin(user.getProfileBackgroundColor(), user.getProfileBorderColor(), user.getProfileImage(),
                        user.getProfileFrame(), theme),
                completionRepository.countByUserIdAndArchivedFalse(userId),
                completionRepository.countByUserIdAndCertifiedAtIsNotNull(userId),
                quoteRepository.countPublicByAuthor(userId),
                userId.equals(viewerId));
    }

    /** 공개 책장 (보관함 제외, 읽기 전용) @throws BusinessException PROFILE_NOT_FOUND */
    public UserProfileDto.Bookcase getBookcase(Long viewerId, Long userId) {
        visibleUser(viewerId, userId);
        List<Bookshelf> shelves = bookshelfRepository.findByUserIdOrderByPositionAscIdAsc(userId);
        List<BookCompletion> onShelves = completionRepository.findShelfByUserId(userId).stream()
                .filter(c -> !c.isArchived())
                .toList();

        // 책장이 정해지지 않은 책(책장을 한 번도 열지 않은 사람 등)은 첫 번째 책장에 보여 준다
        Long firstShelfId = shelves.isEmpty() ? 0L : shelves.get(0).getId();
        List<ShelfBookResponseDto> books = onShelves.stream()
                .map(ShelfBookResponseDto::from)
                .map(b -> b.shelfId() == null ? withShelf(b, firstShelfId) : b)
                .toList();

        Map<Long, Long> counts = new LinkedHashMap<>();
        books.forEach(b -> counts.merge(b.shelfId(), 1L, Long::sum));
        List<BookshelfResponseDto> shelfDtos = new ArrayList<>(shelves.stream()
                .map(s -> BookshelfResponseDto.of(s, counts.getOrDefault(s.getId(), 0L)))
                .toList());
        if (shelfDtos.isEmpty() && !books.isEmpty()) {
            shelfDtos.add(new BookshelfResponseDto(0L, "책장", 0, books.size()));
        }
        return new UserProfileDto.Bookcase(shelfDtos, books);
    }

    /** 남긴 공개 글 (최신순, 보는 사람 기준 좋아요 · 저장 상태) @throws BusinessException PROFILE_NOT_FOUND */
    public PageResponse<QuoteResponse> getQuotes(Long viewerId, Long userId, Pageable pageable) {
        visibleUser(viewerId, userId);
        return quoteService.getPublicQuotesOf(userId, viewerId, pageable);
    }

    /** 있는 사람이고, 서로 차단하지 않았으면 돌려준다 */
    private User visibleUser(Long viewerId, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROFILE_NOT_FOUND));
        if (viewerId != null && !Objects.equals(viewerId, userId)
                && (userBlockRepository.existsByBlockerIdAndBlockedId(viewerId, userId)
                || userBlockRepository.existsByBlockerIdAndBlockedId(userId, viewerId))) {
            throw new BusinessException(ErrorCode.PROFILE_NOT_FOUND);
        }
        return user;
    }

    private static ShelfBookResponseDto withShelf(ShelfBookResponseDto b, Long shelfId) {
        return new ShelfBookResponseDto(b.completionId(), b.book(), b.completedAt(), b.coverColor(), b.certified(),
                b.certifiedAt(), b.earnedPoint(), b.shelfOrder(), b.archived(), shelfId, b.paletteColors(),
                b.spineImageUrl(), b.productUrl(), b.yes24Pending());
    }
}
