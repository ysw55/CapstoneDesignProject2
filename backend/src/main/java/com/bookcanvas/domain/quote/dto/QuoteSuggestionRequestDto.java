package com.bookcanvas.domain.quote.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 글쓰기 화면의 'AI 작성' 요청
 *
 * @param bookTitle 고른 책 제목
 * @param author    저자 (모르면 비워도 됨)
 * @param tagLabel  상황 태그 이름 (예: "위로가 필요할 때") — DB 의 tag.name 과 일치해야 함
 */
public record QuoteSuggestionRequestDto(

        @NotBlank(message = "책을 먼저 골라 주세요.")
        @Size(max = 300, message = "책 제목은 300자 이하로 입력해 주세요.")
        String bookTitle,

        @Size(max = 200, message = "저자는 200자 이하로 입력해 주세요.")
        String author,

        @NotBlank(message = "어떤 순간에 읽으면 좋을지 먼저 골라 주세요.")
        String tagLabel
) {
    public QuoteSuggestionRequestDto {
        bookTitle = bookTitle == null ? null : bookTitle.trim();
        author = author == null ? null : author.trim();
        tagLabel = tagLabel == null ? null : tagLabel.trim();
    }
}
