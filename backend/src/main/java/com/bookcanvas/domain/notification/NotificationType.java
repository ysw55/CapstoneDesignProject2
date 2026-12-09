package com.bookcanvas.domain.notification;

/** 알림 종류 — SYSTEM 은 서비스 공지 · 업데이트, 나머지는 내 글에 다른 사람이 남긴 활동 */
public enum NotificationType {
    SYSTEM, LIKE, BOOKMARK, COMMENT
}
