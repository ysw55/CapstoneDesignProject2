package com.bookcanvas.domain.notification;

/** 회원가입이 커밋됐다는 사건 — 환영 · 업데이트 공지를 보낸다 */
public record UserJoinedEvent(Long userId) {
}
