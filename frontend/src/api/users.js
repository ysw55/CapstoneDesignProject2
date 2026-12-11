import { apiFetch } from './client';

/**
 * 다른 사람 프로필 (비로그인도 볼 수 있어요. 로그인했으면 좋아요 · 저장 상태가 내 기준으로 와요)
 * 없는 사람 · 탈퇴한 사람 · 서로 차단한 사람은 404 PROFILE_NOT_FOUND
 */

/** @returns {Promise<{ userId, nickname, bio, skin: { profileBackgroundColor, profileBorderColor, profileImage, profileFrame, bookTheme }, bookCount, certifiedBookCount, quoteCount, mine }>} */
export const fetchUserProfile = (userId) => apiFetch(`/api/users/${userId}/profile`);

/** 공개 책장 (보관함 제외) @returns {Promise<{ shelves: object[], books: object[] }>} — books 는 mapShelfBook 으로 */
export const fetchUserBooks = (userId) => apiFetch(`/api/users/${userId}/books`);

/** 남긴 글 (최신순) @returns {Promise<{ content: object[], totalElements, last, pageNumber }>} — content 는 mapQuote 로 */
export const fetchUserQuotes = (userId, { page = 0, size = 20 } = {}) =>
  apiFetch(`/api/users/${userId}/quotes?page=${page}&size=${size}`);
