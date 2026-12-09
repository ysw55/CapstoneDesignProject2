package com.bookcanvas.domain.notification;

import com.bookcanvas.domain.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 인앱 알림 한 건 (받는 사람마다 한 행).
 *
 * <p>targetQuoteId 는 FK 를 걸지 않는다 — 글이 지워져도 알림은 남고, 누르면 화면이 '삭제된 글이에요'를 보여 준다.
 * 시스템 공지는 noticeKey 로 같은 공지가 한 사람에게 두 번 가지 않게 한다 (uk_notification_notice).
 */
@Entity
@Table(name = "notification",
        indexes = @Index(name = "idx_notification_recipient", columnList = "recipient_id, notification_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_notice", columnNames = {"recipient_id", "notice_key"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false, foreignKey = @ForeignKey(name = "fk_notification_recipient"))
    private User recipient;

    /** 행동한 사람 (시스템 공지면 null) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id", foreignKey = @ForeignKey(name = "fk_notification_actor"))
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 300)
    private String message;

    /** 누르면 이동할 글 (시스템 공지면 null) */
    @Column(name = "target_quote_id")
    private Long targetQuoteId;

    /** 시스템 공지 구분 키 (예: welcome, update-2026-12) — 활동 알림은 null */
    @Column(name = "notice_key", length = 60)
    private String noticeKey;

    @ColumnDefault("false")
    @Column(name = "is_read", nullable = false)
    private boolean read;

    @CreatedDate
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    static Notification activity(User recipient, User actor, NotificationType type, String title, String message, Long quoteId) {
        Notification n = new Notification();
        n.recipient = recipient;
        n.actor = actor;
        n.type = type;
        n.title = title;
        n.message = message;
        n.targetQuoteId = quoteId;
        return n;
    }

    static Notification system(User recipient, String noticeKey, String title, String message) {
        Notification n = new Notification();
        n.recipient = recipient;
        n.type = NotificationType.SYSTEM;
        n.noticeKey = noticeKey;
        n.title = title;
        n.message = message;
        return n;
    }

    void markRead() {
        this.read = true;
    }

    /** 같은 사람이 같은 글에 다시 누른 경우: 새 알림 대신 시간만 앞으로 */
    void bump(LocalDateTime now) {
        this.createdAt = now;
    }
}
