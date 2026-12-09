package com.bookcanvas.domain.ranking;

import com.bookcanvas.domain.book.entity.Book;
import com.bookcanvas.domain.book.repository.BookRepository;
import com.bookcanvas.domain.quote.entity.Quote;
import com.bookcanvas.domain.ranking.dto.BookRankingResponseDto;
import com.bookcanvas.domain.ranking.dto.BookRankingResponseDto.BookInfo;
import com.bookcanvas.domain.ranking.dto.BookRankingResponseDto.Item;
import com.bookcanvas.domain.ranking.dto.BookRankingResponseDto.TopQuote;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 도서 랭킹 (전체 · 월간 · 추천 수)
 *
 * <p>발행되는 쿼리 수는 순위 개수와 상관없이 고정: 순위 1 + 책 정보 1 + 독자 수 1 + 좋아요 수 1 + 대표 문장 2
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RankingService {

    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 50;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final RankingQueryRepository rankingQueryRepository;
    private final BookRepository bookRepository;

    /**
     * @param typeParam  "all" | "monthly" | "likes" (비우면 all)
     * @param monthParam monthly 일 때 대상 월 "yyyy-MM" (비우면 이번 달, 한국 시간 기준)
     * @param limit      1 ~ {@value #MAX_LIMIT}
     */
    public BookRankingResponseDto getBookRanking(String typeParam, String monthParam, int limit) {
        RankingType type = RankingType.from(typeParam);
        int size = Math.min(Math.max(limit, 1), MAX_LIMIT);

        YearMonth month = type == RankingType.MONTHLY ? parseMonth(monthParam) : null;
        List<Object[]> scoreRows = switch (type) {
            case ALL -> rankingQueryRepository.topBooksByReaders(size);
            case MONTHLY -> rankingQueryRepository.topBooksByReadersBetween(month.atDay(1), month.atEndOfMonth(), size);
            case LIKES -> rankingQueryRepository.topBooksByLikes(size);
        };

        return new BookRankingResponseDto(type.key(), month == null ? null : month.toString(), toItems(scoreRows));
    }

    // =========================================================================

    /** [bookId, score] 순위 → 화면용 항목 (책 정보 · 보조 숫자 · 대표 문장 채우기) */
    private List<Item> toItems(List<Object[]> scoreRows) {
        if (scoreRows.isEmpty()) return List.of();

        List<Long> bookIds = scoreRows.stream().map(r -> (Long) r[0]).toList();
        Map<Long, Book> books = bookRepository.findAllById(bookIds).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));
        Map<Long, Long> readers = rankingQueryRepository.readerCounts(bookIds);
        Map<Long, Long> likes = rankingQueryRepository.likeCounts(bookIds);
        Map<Long, TopQuote> topQuotes = topQuotes(bookIds);

        List<Item> items = new ArrayList<>();
        int rank = 0;
        long previousScore = -1;
        for (int i = 0; i < scoreRows.size(); i++) {
            long bookId = (Long) scoreRows.get(i)[0];
            long score = (Long) scoreRows.get(i)[1];
            // 동점이면 같은 순위 (1, 2, 2, 4 …)
            if (score != previousScore) rank = i + 1;
            previousScore = score;

            Book book = books.get(bookId);
            if (book == null) continue; // 집계 직후 삭제된 경우
            items.add(new Item(rank, score, BookInfo.from(book),
                    readers.getOrDefault(bookId, 0L), likes.getOrDefault(bookId, 0L), topQuotes.get(bookId)));
        }
        return items;
    }

    /** 책마다 좋아요가 가장 많은 공개 글 하나 (동점이면 최근 글) */
    private Map<Long, TopQuote> topQuotes(List<Long> bookIds) {
        Map<Long, long[]> best = new HashMap<>(); // bookId → [quoteId, likeCount]
        for (Object[] r : rankingQueryRepository.quoteLikeCounts(bookIds)) {
            long quoteId = (Long) r[0];
            long bookId = (Long) r[1];
            long count = (Long) r[2];
            long[] current = best.get(bookId);
            if (current == null || count > current[1] || (count == current[1] && quoteId > current[0])) {
                best.put(bookId, new long[]{quoteId, count});
            }
        }
        if (best.isEmpty()) return Map.of();

        Map<Long, Quote> quotes = rankingQueryRepository.findQuotesWithUser(best.values().stream().map(v -> v[0]).toList())
                .stream().collect(Collectors.toMap(Quote::getId, Function.identity()));

        Map<Long, TopQuote> result = new HashMap<>();
        best.forEach((bookId, v) -> {
            Quote q = quotes.get(v[0]);
            if (q != null) result.put(bookId, new TopQuote(q.getId(), q.getContent(), q.getUser().getUsername(), v[1]));
        });
        return result;
    }

    private static YearMonth parseMonth(String value) {
        if (value == null || value.isBlank()) return YearMonth.now(KST);
        try {
            return YearMonth.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.INVALID_RANKING_MONTH);
        }
    }
}
