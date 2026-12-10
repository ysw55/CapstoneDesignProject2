package com.bookcanvas.domain.user.profile;

import com.bookcanvas.domain.quote.dto.QuoteResponse;
import com.bookcanvas.global.common.dto.PageResponse;
import com.bookcanvas.global.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 다른 사람 프로필 API (비로그인도 가능 — 로그인했으면 차단 · 좋아요 상태를 그 사람 기준으로)
 *
 * <ul>
 *   <li>{@code GET /api/users/{userId}/profile} — 프로필 카드 (스킨 · 책 완독 테마 · 책 수 · 글 수)</li>
 *   <li>{@code GET /api/users/{userId}/books} — 공개 책장 (보관함 제외, 읽기 전용)</li>
 *   <li>{@code GET /api/users/{userId}/quotes} — 남긴 공개 글 (최신순, {@code ?page=&size=})</li>
 * </ul>
 * 없는 사람 · 탈퇴한 사람 · 서로 차단한 사람은 404 PROFILE_NOT_FOUND.
 */
@RestController
@RequestMapping("/api/users/{userId}")
@RequiredArgsConstructor
public class UserProfileController {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Sort LATEST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final UserProfileService userProfileService;

    @GetMapping("/profile")
    public ResponseEntity<UserProfileDto.Profile> profile(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long userId) {
        return ResponseEntity.ok(userProfileService.getProfile(viewer(authUser), userId));
    }

    @GetMapping("/books")
    public ResponseEntity<UserProfileDto.Bookcase> books(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long userId) {
        return ResponseEntity.ok(userProfileService.getBookcase(viewer(authUser), userId));
    }

    @GetMapping("/quotes")
    public ResponseEntity<PageResponse<QuoteResponse>> quotes(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), LATEST);
        return ResponseEntity.ok(userProfileService.getQuotes(viewer(authUser), userId, pageable));
    }

    private static Long viewer(AuthUser authUser) {
        return authUser == null ? null : authUser.userId();
    }
}
