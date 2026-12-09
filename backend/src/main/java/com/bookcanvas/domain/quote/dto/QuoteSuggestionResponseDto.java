package com.bookcanvas.domain.quote.dto;

/**
 * 'AI 작성' 결과
 *
 * @param suggestion 입력창에 바로 넣을 수 있는 한 줄 (따옴표 · 머리말 없음)
 */
public record QuoteSuggestionResponseDto(String suggestion) {
}
