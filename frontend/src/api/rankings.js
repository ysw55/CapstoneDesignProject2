import { apiFetch } from './client';

/**
 * 도서 랭킹 (공개 API — 로그인 없이도 조회 가능)
 * @param {{ type: 'all' | 'monthly' | 'likes', month?: string, limit?: number }} params  month: "2026-11" (monthly 일 때만)
 * @returns {Promise<{
 *   type: string,
 *   month: string | null,
 *   items: {
 *     rank: number,          // 점수가 같으면 같은 순위
 *     score: number,         // all·monthly: 독자 수, likes: 좋아요 합계
 *     book: { bookId, title, author, coverImageUrl, spineImageUrl, productUrl },
 *     readerCount: number,   // 전체 기간 독자 수
 *     likeCount: number,     // 그 책 글들이 받은 좋아요 합계
 *     topQuote: { quoteId, content, username, likeCount } | null,
 *   }[]
 * }>}
 */
export const fetchBookRanking = ({ type, month, limit = 10 }) => {
  const params = new URLSearchParams({ type, limit: String(limit) });
  if (month) params.set('month', month);
  return apiFetch(`/api/rankings/books?${params}`, { auth: false });
};
