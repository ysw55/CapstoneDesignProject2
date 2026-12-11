package com.bookcanvas.domain.shop;

import com.bookcanvas.domain.user.dto.UserResponseDto;
import com.bookcanvas.global.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 상점 API (JWT 필요)
 *
 * <ul>
 *   <li>{@code GET /api/shop} — 내가 완독 인증한 책들의 표지 테마 상품 (최근 인증 순, 없으면 빈 목록)</li>
 *   <li>{@code POST /api/shop/books/{bookCompletionId}/purchase} — 책 표지 테마를 포인트(100P)로 산다
 *       → 200 { user, theme }. 남의 책 404 · 인증 전 400 · 이미 삼 409 · 포인트 부족 400</li>
 *   <li>{@code POST /api/shop/items/{code}/purchase} — 테두리 장식 구매 → 200 + 갱신된 내 정보</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/shop")
@RequiredArgsConstructor
public class ShopController {

    private final ShopService shopService;

    @GetMapping
    public ResponseEntity<List<ShopDto.BookThemeItem>> getBookThemeItems(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(shopService.getBookThemeItems(authUser.userId()));
    }

    @PostMapping("/books/{bookCompletionId}/purchase")
    public ResponseEntity<ShopDto.BookThemePurchaseResponse> purchaseBookTheme(
            @AuthenticationPrincipal AuthUser authUser, @PathVariable Long bookCompletionId) {
        return ResponseEntity.ok(shopService.purchaseBookTheme(authUser.userId(), bookCompletionId));
    }

    @PostMapping("/items/{code}/purchase")
    public ResponseEntity<UserResponseDto> purchase(@AuthenticationPrincipal AuthUser authUser, @PathVariable String code) {
        return ResponseEntity.ok(shopService.purchase(authUser.userId(), code));
    }
}
