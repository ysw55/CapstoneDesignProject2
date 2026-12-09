import { apiFetch } from './client';

/**
 * 인앱 알림 API (JWT 필수)
 * 항목: { notificationId, type: 'SYSTEM'|'LIKE'|'BOOKMARK'|'COMMENT', title, message, actorId, actorName, targetQuoteId, read, createdAt }
 */

/** 내 알림 최신순 (최대 50건) */
export const fetchNotifications = () => apiFetch('/api/notifications');

/** @returns {Promise<{ unreadCount: number }>} */
export const fetchUnreadCount = () => apiFetch('/api/notifications/unread-count');

export const markNotificationRead = (id) => apiFetch(`/api/notifications/${id}/read`, { method: 'PUT' });

/** @returns {Promise<{ unreadCount: 0 }>} */
export const markAllNotificationsRead = () => apiFetch('/api/notifications/read-all', { method: 'PUT' });
