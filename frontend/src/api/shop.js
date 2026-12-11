import { apiFetch } from './client';

/**
 * 상점 — 완독 인증한 책마다 표지 프로필 테마 상품 하나 (최근 인증 순, 없으면 빈 배열)
 * @returns {Promise<{ bookCompletionId, bookKey, bookTitle, author, coverImageUrl, coverColor, price, purchased, themeReady }[]>}
 */
export const fetchShop = () => apiFetch('/api/shop');

/**
 * 완독한 책의 표지 테마를 포인트로 사요. 처음 사는 책이면 AI 가 표지를 읽고 테마를 만들어요(theme.generating).
 * 실패: 404 남의 책 · 400 BOOK_THEME_NOT_CERTIFIED · 409 BOOK_THEME_ALREADY_PURCHASED · 400 NOT_ENOUGH_POINT
 * @returns {Promise<{ user: object, theme: object | null }>}
 */
export const purchaseBookTheme = (bookCompletionId) =>
  apiFetch(`/api/shop/books/${bookCompletionId}/purchase`, { method: 'POST' });

/** 테두리 장식 구매 — 포인트 차감 후 갱신된 내 정보를 돌려준다 (이미 보유/포인트 부족이면 오류) */
export const purchaseItem = (code) => apiFetch(`/api/shop/items/${code}/purchase`, { method: 'POST' });
