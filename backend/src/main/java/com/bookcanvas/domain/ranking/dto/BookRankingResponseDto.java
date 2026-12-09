package com.bookcanvas.domain.ranking.dto;

import com.bookcanvas.domain.book.entity.Book;

import java.util.List;

/**
 * 도서 랭킹 응답
 *
 * <pre>{@code
 * {
 *   "type": "monthly",
 *   "month": "2026-11",          // monthly 일 때만, 그 외 null
 *   "items": [
 *     {
 *       "rank": 1,
 *       "score": 3,                // 이 기준의 순위 점수 (all·monthly: 독자 수, likes: 좋아요 합계)
 *       "book": { "bookId": 5, "title": "데미안", "author": "헤르만 헤세", "coverImageUrl": "...", ... },
 *       "readerCount": 12,         // 전체 기간 독자 수
 *       "likeCount": 40,           // 이 책으로 쓴 공개 글들의 좋아요 합계
 *       "topQuote": { "quoteId": 7, "content": "새는 알에서...", "username": "moonreader_", "likeCount": 18 }
 *     }
 *   ]
 * }
 * }</pre>
 * 점수가 같으면 순위도 같다 (1, 2, 2, 4 …).
 */
public record BookRankingResponseDto(
        String type,
        String month,
        List<Item> items
) {

    public record Item(
            int rank,
            long score,
            BookInfo book,
            long readerCount,
            long likeCount,
            TopQuote topQuote
    ) {}

    public record BookInfo(
            Long bookId,
            String title,
            String author,
            String coverImageUrl,
            String spineImageUrl,
            String productUrl
    ) {
        public static BookInfo from(Book b) {
            return new BookInfo(b.getId(), b.getTitle(), b.getAuthor(), b.getCoverImageUrl(), b.getSpineImageUrl(), b.getProductUrl());
        }
    }

    /** 그 책으로 쓴 글 중 좋아요를 가장 많이 받은 문장 (없으면 null) */
    public record TopQuote(Long quoteId, String content, String username, long likeCount) {}
}
