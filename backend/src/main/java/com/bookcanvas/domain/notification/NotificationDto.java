package com.bookcanvas.domain.notification;

import java.time.LocalDateTime;

/**
 * 알림 응답
 *
 * @param actorName     행동한 사람 닉네임 (시스템 공지면 null)
 * @param targetQuoteId 누르면 이동할 글 (시스템 공지면 null)
 */
public record NotificationDto(
        Long notificationId,
        NotificationType type,
        String title,
        String message,
        Long actorId,
        String actorName,
        Long targetQuoteId,
        boolean read,
        LocalDateTime createdAt
) {
    public static NotificationDto from(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                n.getActor() == null ? null : n.getActor().getId(),
                n.getActor() == null ? null : n.getActor().getUsername(),
                n.getTargetQuoteId(), n.isRead(), n.getCreatedAt());
    }

    /** 읽지 않은 알림 수 */
    public record UnreadCount(long unreadCount) {
    }
}
