package com.bookcanvas.domain.quote.controller;

import com.bookcanvas.domain.quote.dto.QuoteSuggestionRequestDto;
import com.bookcanvas.domain.quote.dto.QuoteSuggestionResponseDto;
import com.bookcanvas.domain.quote.service.QuoteSuggestionService;
import com.bookcanvas.global.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 글쓰기 'AI 작성' API (JWT 필수 — SecurityConfig 의 anyRequest().authenticated())
 *
 * <p>{@code POST /api/quotes/ai-suggestion} — 본문 {@code { bookTitle, author?, tagLabel }} →
 * {@code { suggestion }}. 저장하지 않고 문장만 돌려준다.
 * <ul>
 *   <li>400 {@code INVALID_INPUT} / {@code INVALID_TAG}: 책 · 상황 태그가 없거나 없는 태그</li>
 *   <li>429 {@code AI_SUGGESTION_TOO_MANY}: 한 사용자가 1분에 10번 넘게 호출</li>
 *   <li>502 {@code AI_SUGGESTION_FAILED}: 모델이 쓸 만한 문장을 주지 않음 (안전 필터 등)</li>
 *   <li>503 {@code AI_SUGGESTION_UNAVAILABLE}: Gemini 키가 없거나 호출 실패</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/quotes/ai-suggestion")
@RequiredArgsConstructor
public class QuoteSuggestionController {

    private final QuoteSuggestionService quoteSuggestionService;

    @PostMapping
    public ResponseEntity<QuoteSuggestionResponseDto> suggest(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody QuoteSuggestionRequestDto request
    ) {
        return ResponseEntity.ok(quoteSuggestionService.suggest(authUser.userId(), request));
    }
}
