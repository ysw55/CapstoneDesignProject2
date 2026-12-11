package com.bookcanvas.domain.notification;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** 최신순 (행동한 사람을 함께 읽어 N+1 을 막는다) */
    @Query("SELECT n FROM Notification n LEFT JOIN FETCH n.actor WHERE n.recipient.id = :recipientId ORDER BY n.createdAt DESC, n.id DESC")
    List<Notification> findLatest(@Param("recipientId") Long recipientId, Pageable pageable);

    long countByRecipientIdAndReadFalse(Long recipientId);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    /** 좋아요 · 북마크 중복 알림 확인용 */
    Optional<Notification> findFirstByRecipientIdAndActorIdAndTypeAndTargetQuoteId(
            Long recipientId, Long actorId, NotificationType type, Long targetQuoteId);

    boolean existsByRecipientIdAndNoticeKey(Long recipientId, String noticeKey);

    @Query("SELECT n.recipient.id FROM Notification n WHERE n.noticeKey = :noticeKey")
    List<Long> findRecipientIdsByNoticeKey(@Param("noticeKey") String noticeKey);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notification n SET n.read = true WHERE n.recipient.id = :recipientId AND n.read = false")
    int markAllRead(@Param("recipientId") Long recipientId);

    /** 이미 보낸 공지의 문구를 지금 문구로 맞춘다 (앱 이름 · 오타 수정 등) */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notification n SET n.title = :title, n.message = :message "
            + "WHERE n.noticeKey = :noticeKey AND (n.title <> :title OR n.message <> :message)")
    int syncNoticeText(@Param("noticeKey") String noticeKey, @Param("title") String title, @Param("message") String message);
}
