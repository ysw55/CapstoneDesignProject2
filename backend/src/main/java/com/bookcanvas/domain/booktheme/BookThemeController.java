package com.bookcanvas.domain.booktheme;

import com.bookcanvas.global.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 책 완독 테마 API (JWT 필수)
 *
 * <p>{@code GET /api/books/completions/themes} — 내가 완독 인증한 책들의 프로필 테마 (최근 인증 순).
 * 프로필 꾸미기 > 책 완독 목록에 쓰고, 적용은 {@code PUT /api/auth/profile-skin} 의 {@code bookThemeId} 로 한다.
 */
@RestController
@RequestMapping("/api/books/completions/themes")
@RequiredArgsConstructor
public class BookThemeController {

    private final BookThemeService bookThemeService;

    @GetMapping
    public ResponseEntity<List<BookThemeDto>> getMyThemes(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(bookThemeService.getMyThemes(authUser.userId()));
    }
}
