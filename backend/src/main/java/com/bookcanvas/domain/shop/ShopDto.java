package com.bookcanvas.domain.shop;

import com.bookcanvas.domain.booktheme.BookThemeDto;
import com.bookcanvas.domain.user.dto.UserResponseDto;

/** 상점 응답 */
public final class ShopDto {

    private ShopDto() {
    }

    /**
     * 상점의 책 완독 테마 상품 한 개 — 내가 완독 인증한 책 한 권
     *
     * @param bookCompletionId 살 때 보내는 id ({@code POST /api/shop/books/{bookCompletionId}/purchase})
     * @param bookKey          책 테마를 찾는 키 (같은 책을 여러 번 인증해도 하나)
     * @param price            가격 (포인트)
     * @param purchased        내가 이미 샀는지 → 프로필 꾸미기 > 책 완독 에서 고를 수 있다
     * @param themeReady       다른 사람이 먼저 사서 AI 표지 테마가 이미 만들어져 있는지 (사면 바로 받는다)
     * @param coverColor       표지 그림이 없을 때 쓰는 내 책장 표지 색
     */
    public record BookThemeItem(
            Long bookCompletionId,
            String bookKey,
            String bookTitle,
            String author,
            String coverImageUrl,
            int price,
            boolean purchased,
            boolean themeReady,
            String coverColor
    ) {
    }

    /**
     * 책 테마를 산 결과
     *
     * @param user  포인트가 줄어든 내 정보
     * @param theme 산 테마 ({@code generating} 이면 AI 가 만드는 중). 테마 준비가 잠깐 실패하면 null — 구매는 그대로 성공
     */
    public record BookThemePurchaseResponse(UserResponseDto user, BookThemeDto theme) {
    }
}
