package com.bookcanvas.domain.ranking;

import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;

import java.util.Locale;

/**
 * 도서 랭킹 기준
 * <ul>
 *   <li>{@link #ALL}     전체 — 역대 가장 많은 사용자가 책장에 등록(완독)한 책</li>
 *   <li>{@link #MONTHLY} 월간 — 그 달에 다 읽은(완독 날짜 기준) 사용자가 가장 많은 책</li>
 *   <li>{@link #LIKES}   추천 수 — 그 책으로 쓴 공개 글들이 받은 좋아요 합계가 가장 많은 책</li>
 * </ul>
 */
public enum RankingType {
    ALL, MONTHLY, LIKES;

    /** "all" / "monthly" / "likes" (대소문자 무관). 비어 있으면 ALL */
    public static RankingType from(String value) {
        if (value == null || value.isBlank()) return ALL;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_RANKING_TYPE);
        }
    }

    /** 응답에 쓰는 소문자 이름 */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
