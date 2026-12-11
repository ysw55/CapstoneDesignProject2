package com.bookcanvas.domain.quote.dto;

import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;

import java.util.Locale;

/**
 * 커뮤니티 검색 기준 — {@code GET /api/quotes?searchType=...&keyword=...}
 */
public enum QuoteSearchType {
    /** 책 제목 (기본값) */
    BOOK_TITLE,
    /** 저자 이름 */
    AUTHOR,
    /** 작성자 닉네임 */
    USER;

    /** 비어 있으면 책 제목, 모르는 값이면 400 INVALID_SEARCH_TYPE */
    public static QuoteSearchType from(String value) {
        if (value == null || value.isBlank()) return BOOK_TITLE;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_SEARCH_TYPE);
        }
    }
}
