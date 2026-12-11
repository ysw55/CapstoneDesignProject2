package com.bookcanvas.domain.ranking;

import com.bookcanvas.domain.ranking.dto.BookRankingResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 랭킹 API (공개 — 비로그인도 조회 가능)
 *
 * <p><b>Base URL:</b> {@code /api/rankings}
 * <pre>
 *   GET /api/rankings/books?type=all                       전체: 역대 가장 많이 등록(완독)된 책
 *   GET /api/rankings/books?type=monthly&amp;month=2026-11   월간: 그 달 완독 독자 수 (month 생략 시 이번 달)
 *   GET /api/rankings/books?type=likes                     추천 수: 그 책 글들이 받은 좋아요 합계
 *   공통: &amp;limit=10 (1~50)
 * </pre>
 */
@RestController
@RequestMapping("/api/rankings")
@RequiredArgsConstructor
public class RankingController {

    private final RankingService rankingService;

    @GetMapping("/books")
    public ResponseEntity<BookRankingResponseDto> getBookRanking(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String month,
            @RequestParam(defaultValue = "" + RankingService.DEFAULT_LIMIT) int limit
    ) {
        return ResponseEntity.ok(rankingService.getBookRanking(type, month, limit));
    }
}
