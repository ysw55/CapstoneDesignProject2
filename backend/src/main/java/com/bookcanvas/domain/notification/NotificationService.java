package com.bookcanvas.domain.notification;

import com.bookcanvas.domain.moderation.UserBlockRepository;
import com.bookcanvas.domain.quote.entity.Quote;
import com.bookcanvas.domain.quote.repository.QuoteRepository;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 인앱 알림 — 내 글 활동(좋아요 · 저장 · 댓글) 알림과 시스템 공지.
 *
 * <ul>
 *   <li>본인 행동, 알림을 끈 사람, 행동한 사람을 차단한 사람에게는 활동 알림을 만들지 않는다.</li>
 *   <li>좋아요 · 저장은 같은 사람 · 같은 글이면 한 번만: 안 읽었으면 시간만 앞으로, 이미 읽었으면 다시 만들지 않는다
 *       (눌렀다 취소했다 반복해도 알림이 쌓이지 않게). 댓글은 매번 새 알림.</li>
 *   <li>활동 알림은 원래 요청이 커밋된 뒤 별도 트랜잭션에서 만들고 오류는 로그만 남긴다 — 알림 때문에 좋아요 · 댓글이 실패하지 않는다.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    static final int LIST_LIMIT = 50;
    private static final int PREVIEW_LENGTH = 40;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    /** 가입 환영 공지 */
    public static final SystemNotice WELCOME = new SystemNotice("welcome", "환영해요",
            "흔적에 오신 걸 환영해요! 마음에 남은 한 문장을 기록하고, 완독한 책으로 나만의 서재를 꾸며 보세요.", true);
    /** 지금 알리는 업데이트 공지 — 새 공지는 key 를 바꿔 추가한다 */
    public static final SystemNotice CURRENT_UPDATE = new SystemNotice("update-2026-12", "새 기능이 열렸어요",
            "AI 한 줄 작성과 완독 표지 테마 기능이 새로 열렸어요. 글쓰기의 'AI 작성'과 프로필 꾸미기의 '책 완독'을 만나 보세요.", true);

    /**
     * @param important true 면 서비스 알림을 꺼 둔 사람에게도 보낸다
     */
    public record SystemNotice(String key, String title, String message, boolean important) {
    }

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final QuoteRepository quoteRepository;
    private final UserBlockRepository userBlockRepository;

    // ── 조회 · 읽음 ──

    /** 내 알림 최신순 (최대 50건) */
    public List<NotificationDto> getMyNotifications(Long userId) {
        return notificationRepository.findLatest(userId, PageRequest.of(0, LIST_LIMIT)).stream()
                .map(NotificationDto::from)
                .toList();
    }

    public NotificationDto.UnreadCount countUnread(Long userId) {
        return new NotificationDto.UnreadCount(notificationRepository.countByRecipientIdAndReadFalse(userId));
    }

    /** @throws BusinessException NOTIFICATION_NOT_FOUND — 없거나 남의 알림 */
    @Transactional
    public NotificationDto markRead(Long userId, Long notificationId) {
        Notification n = notificationRepository.findByIdAndRecipientId(notificationId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND));
        n.markRead();
        return NotificationDto.from(n);
    }

    @Transactional
    public NotificationDto.UnreadCount markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
        return new NotificationDto.UnreadCount(0);
    }

    // ── 활동 알림 ──

    /** 좋아요 · 저장 · 댓글이 커밋된 뒤 알림을 만든다. 어떤 오류도 밖으로 던지지 않는다 */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onQuoteActivity(QuoteActivityEvent event) {
        try {
            notifyActivity(event);
        } catch (Exception e) {
            log.warn("[Notification] 활동 알림 만들기 실패 - {}: {}", event, e.getMessage());
        }
    }

    private void notifyActivity(QuoteActivityEvent event) {
        Optional<Quote> quote = quoteRepository.findById(event.quoteId());
        if (quote.isEmpty()) return; // 그사이 글이 지워짐
        User recipient = quote.get().getUser();
        if (recipient.getId().equals(event.actorId())) return; // 내 글에 내가 한 행동
        if (!recipient.isNotificationEnabled()) return;
        if (userBlockRepository.existsByBlockerIdAndBlockedId(recipient.getId(), event.actorId())) return;
        User actor = userRepository.findById(event.actorId()).orElse(null);
        if (actor == null) return;

        if (event.type() != NotificationType.COMMENT) {
            Optional<Notification> same = notificationRepository.findFirstByRecipientIdAndActorIdAndTypeAndTargetQuoteId(
                    recipient.getId(), actor.getId(), event.type(), event.quoteId());
            if (same.isPresent()) {
                if (!same.get().isRead()) same.get().bump(LocalDateTime.now(KST));
                return;
            }
        }
        notificationRepository.save(Notification.activity(recipient, actor, event.type(),
                title(event.type()), message(event, actor.getUsername()), event.quoteId()));
    }

    static String title(NotificationType type) {
        return switch (type) {
            case LIKE -> "좋아요";
            case BOOKMARK -> "저장";
            case COMMENT -> "댓글";
            case SYSTEM -> "알림";
        };
    }

    static String message(QuoteActivityEvent event, String actorName) {
        return switch (event.type()) {
            case LIKE -> actorName + "님이 회원님의 문장에 좋아요를 눌렀어요.";
            case BOOKMARK -> actorName + "님이 회원님의 문장을 저장했어요.";
            case COMMENT -> actorName + "님이 댓글을 남겼어요: \"" + preview(event.commentPreview()) + "\"";
            case SYSTEM -> "";
        };
    }

    /** 줄바꿈을 한 칸으로, 길면 40자 + … */
    static String preview(String text) {
        String t = text == null ? "" : text.replaceAll("\\s+", " ").strip();
        return t.length() > PREVIEW_LENGTH ? t.substring(0, PREVIEW_LENGTH).strip() + "…" : t;
    }

    // ── 시스템 공지 ──

    /** 가입 직후: 환영 공지 + 지금의 업데이트 공지 */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onUserJoined(UserJoinedEvent event) {
        try {
            userRepository.findById(event.userId()).ifPresent(user -> {
                sendIfAbsent(user, WELCOME);
                sendIfAbsent(user, CURRENT_UPDATE);
            });
        } catch (Exception e) {
            log.warn("[Notification] 가입 환영 알림 실패 - userId={}: {}", event.userId(), e.getMessage());
        }
    }

    /** 이미 보낸 공지 문구를 지금 문구로 바꾼다. 바뀐 알림 수를 돌려준다. */
    @Transactional
    public int syncNoticeText(SystemNotice notice) {
        return notificationRepository.syncNoticeText(notice.key(), notice.title(), notice.message());
    }

    /**
     * 모든 회원에게 공지를 한 번씩 보낸다 (이미 받은 사람은 건너뜀 — 여러 번 불러도 안전).
     * 중요 공지가 아니면 서비스 알림을 끈 사람은 뺀다.
     *
     * @return 새로 보낸 수
     */
    @Transactional
    public int publish(SystemNotice notice) {
        Set<Long> already = new HashSet<>(notificationRepository.findRecipientIdsByNoticeKey(notice.key()));
        int sent = 0;
        for (User user : userRepository.findAll()) {
            if (already.contains(user.getId())) continue;
            if (!notice.important() && !user.isServiceNotificationEnabled()) continue;
            notificationRepository.save(Notification.system(user, notice.key(), notice.title(), notice.message()));
            sent++;
        }
        return sent;
    }

    private void sendIfAbsent(User user, SystemNotice notice) {
        if (!notice.important() && !user.isServiceNotificationEnabled()) return;
        if (notificationRepository.existsByRecipientIdAndNoticeKey(user.getId(), notice.key())) return;
        notificationRepository.save(Notification.system(user, notice.key(), notice.title(), notice.message()));
    }
}
