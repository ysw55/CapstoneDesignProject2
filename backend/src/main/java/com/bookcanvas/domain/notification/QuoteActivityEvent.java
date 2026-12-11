package com.bookcanvas.domain.notification;

/**
 * 글에 좋아요 · 북마크 · 댓글이 새로 생겼다는 사건 (QuoteService 가 발행).
 * 원래 요청이 커밋된 뒤에 알림을 만들어서, 알림 실패가 좋아요 · 댓글을 되돌리지 않게 한다.
 *
 * @param commentPreview 댓글일 때 본문 (아니면 null)
 */
public record QuoteActivityEvent(NotificationType type, Long actorId, Long quoteId, String commentPreview) {
}
