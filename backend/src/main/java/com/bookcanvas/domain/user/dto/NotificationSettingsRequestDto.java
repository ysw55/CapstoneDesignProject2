package com.bookcanvas.domain.user.dto;

/**
 * 알림 설정 저장 ({@code PUT /api/auth/settings}) — 보낸 값만 바뀌고 null 은 그대로
 *
 * @param notificationEnabled        커뮤니티 알림 (내 글에 좋아요 · 저장 · 댓글)
 * @param serviceNotificationEnabled 서비스 알림 (공지 · 업데이트)
 */
public record NotificationSettingsRequestDto(Boolean notificationEnabled, Boolean serviceNotificationEnabled) {
}
