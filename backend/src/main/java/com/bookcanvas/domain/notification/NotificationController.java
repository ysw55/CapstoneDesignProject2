package com.bookcanvas.domain.notification;

import com.bookcanvas.global.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 인앱 알림 API (JWT 필수)
 *
 * <ul>
 *   <li>{@code GET /api/notifications} — 내 알림 최신순 (시스템 공지 + 활동 알림, 최대 50건)</li>
 *   <li>{@code GET /api/notifications/unread-count} — 읽지 않은 수 {@code { unreadCount }}</li>
 *   <li>{@code PUT /api/notifications/{id}/read} — 하나 읽음 (남의 알림이면 404)</li>
 *   <li>{@code PUT /api/notifications/read-all} — 모두 읽음</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<List<NotificationDto>> list(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(notificationService.getMyNotifications(authUser.userId()));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<NotificationDto.UnreadCount> unreadCount(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(notificationService.countUnread(authUser.userId()));
    }

    @PutMapping("/{notificationId}/read")
    public ResponseEntity<NotificationDto> read(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long notificationId) {
        return ResponseEntity.ok(notificationService.markRead(authUser.userId(), notificationId));
    }

    @PutMapping("/read-all")
    public ResponseEntity<NotificationDto.UnreadCount> readAll(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(notificationService.markAllRead(authUser.userId()));
    }
}
