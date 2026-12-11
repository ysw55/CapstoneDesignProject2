import { apiFetch } from './client';

/**
 * 커뮤니티 피드 API (Spring Boot /api/quotes)
 * 피드·댓글 조회는 비로그인도 가능하고, 토큰이 있으면 liked / mine 이 계산되어 온다.
 */

/** @returns {Promise<{ content: object[], pageNumber, pageSize, totalElements, totalPages, first, last }>} */
export const fetchFeed = ({ page = 0, size = 30 } = {}) => apiFetch(`/api/quotes?page=${page}&size=${size}`);

/** 검색 기준 — 서버의 searchType 값 */
export const SEARCH_TYPES = {
  BOOK_TITLE: 'BOOK_TITLE', // 책 제목
  USER: 'USER', // 작성자 닉네임
  AUTHOR: 'AUTHOR', // 저자
};

/**
 * 커뮤니티 검색 — 고른 기준에 검색어가 들어간 공개 글 (최신순, 대소문자 구분 없음).
 * 상황 태그를 함께 넘기면 그 태그 글 중에서만 찾아요. 차단한 사람의 글은 빠져요.
 * @param {{ searchType: string, keyword: string, tagId?: number|null, page?: number, size?: number }} params
 * @returns {Promise<{ content: object[], pageNumber, totalElements, last, ... }>}
 */
export const searchQuotes = ({ searchType, keyword, tagId = null, page = 0, size = 20 }) => {
  const params = new URLSearchParams({ searchType, keyword, page: String(page), size: String(size) });
  if (tagId != null) params.set('tagIds', String(tagId));
  return apiFetch(`/api/quotes?${params}`);
};

/** 글 하나 (알림에서 열 때) — 지워졌으면 404 QUOTE_NOT_FOUND */
export const fetchQuote = (quoteId) => apiFetch(`/api/quotes/${quoteId}`);

/** @param {{ bookTitle, author, content, tagName }} payload */
export const createQuote = (payload) => apiFetch('/api/quotes', { method: 'POST', body: payload });

/**
 * 글쓰기 'AI 작성' (JWT 필수) — 고른 책과 상황 태그에 어울리는 한 줄을 Gemini 가 만들어 줘요. 저장은 하지 않아요.
 * 실패: 429 AI_SUGGESTION_TOO_MANY(1분 10회 초과), 502 AI_SUGGESTION_FAILED, 503 AI_SUGGESTION_UNAVAILABLE
 * @param {{ bookTitle: string, author?: string, tagLabel: string }} payload
 * @returns {Promise<{ suggestion: string }>}
 */
export const suggestQuote = (payload) => apiFetch('/api/quotes/ai-suggestion', { method: 'POST', body: payload });

export const updateQuote = (quoteId, payload) => apiFetch(`/api/quotes/${quoteId}`, { method: 'PUT', body: payload });

export const deleteQuote = (quoteId) => apiFetch(`/api/quotes/${quoteId}`, { method: 'DELETE' });

/** @returns {Promise<{ quoteId, liked, likeCount }>} */
export const likeQuote = (quoteId) => apiFetch(`/api/quotes/${quoteId}/like`, { method: 'POST' });
export const unlikeQuote = (quoteId) => apiFetch(`/api/quotes/${quoteId}/like`, { method: 'DELETE' });

/** 북마크(저장) — 같은 요청을 여러 번 보내도 결과가 같다 @returns {Promise<{ quoteId, bookmarked }>} */
export const bookmarkQuote = (quoteId) => apiFetch(`/api/quotes/${quoteId}/bookmark`, { method: 'POST' });
export const unbookmarkQuote = (quoteId) => apiFetch(`/api/quotes/${quoteId}/bookmark`, { method: 'DELETE' });

/**
 * 내가 올린 글 (JWT 필수) — 프로필의 "내가 올린 글". 최신순, 피드와 같은 모양
 * @returns {Promise<{ content: object[], totalElements, last, pageNumber, ... }>}
 */
export const fetchMyQuotes = ({ page = 0, size = 20 } = {}) => apiFetch(`/api/quotes/me?page=${page}&size=${size}`);

/**
 * 내 활동 (JWT 필수) — 프로필의 "좋아요 · 저장한 문장". 최근에 누른 순
 * @returns {Promise<{ content: { quote: object, actedAt: string }[], totalElements, last, ... }>}
 */
export const fetchMyLiked = ({ page = 0, size = 20 } = {}) => apiFetch(`/api/quotes/me/liked?page=${page}&size=${size}`);
export const fetchMyBookmarked = ({ page = 0, size = 20 } = {}) =>
  apiFetch(`/api/quotes/me/bookmarked?page=${page}&size=${size}`);

export const fetchComments = (quoteId) => apiFetch(`/api/quotes/${quoteId}/comments`);

export const createComment = (quoteId, content) =>
  apiFetch(`/api/quotes/${quoteId}/comments`, { method: 'POST', body: { content } });
