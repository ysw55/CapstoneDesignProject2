import React, { createContext, useCallback, useContext, useEffect, useMemo, useReducer, useRef } from 'react';
import * as quotesApi from '../api/quotes';
import * as booksApi from '../api/books';
import * as moderationApi from '../api/moderation';
import { useAuth } from './AuthContext';
import { COVER_PALETTE, tagFromName } from '../mockData';
import { relativeTime } from '../utils/format';

/**
 * 앱 전역 데이터 — 백엔드 DB 와 동기화
 * - posts : 커뮤니티 피드 (GET /api/quotes, 비로그인도 조회 가능)
 * - books : 로그인한 계정의 내 책장 (GET /api/books/completions)
 *
 * 로그인/로그아웃/계정 전환 시 자동으로 다시 불러온다.
 *   로그아웃 → 책장 비움, 피드는 liked/mine 없이 다시 조회
 *   다른 계정 로그인 → 그 계정의 책장과 좋아요 상태로 교체
 */

// 이전 버전에서 localStorage 에 저장하던 피드/책장 (이제 서버가 원본이므로 정리)
try {
  localStorage.removeItem('bookcanvas:data:v1');
} catch {
  /* noop */
}

/* ───────── 서버 응답 → 화면용 모양 ───────── */

const initialOf = (name) => name?.trim().charAt(0).toUpperCase() || '?';

export const mapQuote = (q) => ({
  id: q.quoteId,
  userId: q.author.userId,
  userName: q.author.username,
  userInitial: initialOf(q.author.username),
  userSkin: {
    background: q.author.profileBackgroundColor,
    border: q.author.profileBorderColor,
    image: q.author.profileImage,
    frame: q.author.profileFrame,
    bookTheme: q.author.bookTheme ?? null, // 작성자가 적용한 책 완독 테마 (아바타 테두리)
  },
  tag: tagFromName(q.tags[0]?.name ?? ''),
  tagId: q.tags[0]?.tagId ?? null, // 검색할 때 상황 태그 조건으로 서버에 보내요
  bookTitle: q.book.title,
  author: q.book.author,
  quote: q.content,
  likeCount: q.likeCount,
  commentCount: q.commentCount,
  liked: q.liked,
  bookmarked: q.bookmarked, // 내가 저장(북마크)했는지
  mine: q.mine,
  edited: q.edited,
  createdAtRaw: q.createdAt,
  createdAt: relativeTime(q.createdAt),
  comments: null, // 댓글 창을 열 때 불러옴
});

const mapComment = (c) => ({
  id: c.commentId,
  userName: c.author.username,
  userInitial: initialOf(c.author.username),
  text: c.content,
  createdAt: relativeTime(c.createdAt),
});

export const mapShelfBook = (b) => ({
  id: b.completionId,
  title: b.book.title,
  author: b.book.author,
  completedAt: b.completedAt,
  coverColor: b.coverColor,
  coverImageUrl: b.book.coverImageUrl ?? null, // 도서 검색으로 추가한 책의 실제 표지
  paletteColors: b.paletteColors ?? [], // 표지 대표 색 3가지 (책등 3단 꾸밈용, 서버가 표지에서 뽑음)
  spineImageUrl: b.spineImageUrl ?? null, // 예스24 책등 이미지 (등록된 책만)
  productUrl: b.productUrl ?? null, // 예스24 상품 페이지 (책 정보를 보여줄 때 연결해야 하는 이용 조건)
  yes24Pending: Boolean(b.yes24Pending), // 아직 예스24 와 연결되지 않았고 찾아 본 적도 없는 책
  certified: b.certified,
  shelfOrder: b.shelfOrder ?? null, // 직접 정한 위치 (정한 적 없으면 null)
  archived: Boolean(b.archived), // 보관함에 있는 책
  shelfId: b.shelfId ?? null, // 꽂혀 있는 책장
});

export const mapBookshelf = (s) => ({ id: s.shelfId, name: s.name });

/** 책장은 최대 5개 (서버 Bookshelf.MAX_PER_USER 와 같은 값) */
export const MAX_SHELVES = 5;

/**
 * 책장 순서 — 서버(BookCompletionRepository.findShelfByUserId)와 같은 규칙
 * 직접 정한 위치가 없는 책(최근 완독 순)이 앞, 그다음 직접 정한 위치 순
 */
export const compareShelf = (a, b) => {
  if ((a.shelfOrder === null) !== (b.shelfOrder === null)) return a.shelfOrder === null ? -1 : 1;
  if (a.shelfOrder !== b.shelfOrder) return a.shelfOrder - b.shelfOrder;
  return b.completedAt.localeCompare(a.completedAt) || b.id - a.id;
};

/** 내가 쓴 글인지 (서버가 JWT 기준으로 계산해 준 값) */
export const isMyPost = (post) => Boolean(post.mine);

// 팔레트를 순서대로 돌되, 책장 맨 앞 책과 같은 색은 피한다 (새 책 표지 색 기본값)
export function pickCoverColor(books) {
  let i = books.length % COVER_PALETTE.length;
  if (COVER_PALETTE[i] === books[0]?.coverColor) i = (i + 1) % COVER_PALETTE.length;
  return COVER_PALETTE[i];
}

/* ───────── 상태 ───────── */

/** 선택한 책장이 사라졌거나 아직 없으면 첫 번째 책장 */
const validShelfId = (shelves, id) => (shelves.some((s) => s.id === id) ? id : (shelves[0]?.id ?? null));

const initialState = {
  posts: [],
  feedStatus: 'loading', // 'loading' | 'ready' | 'error'
  feedError: null,
  books: [],
  shelves: [], // 내 책장 여러 개 [{ id, name }]
  selectedShelfId: null, // 책장 화면에서 보고 있는 책장
  shelfStatus: 'guest', // 'guest' | 'loading' | 'ready' | 'error'
  shelfError: null,
  highlightPostId: null, // 방금 추가/수정한 항목을 잠깐 강조
  highlightBookId: null,
  highlightBookIsNew: false,
  // 피드(최신 30개) 밖에서 보여 주는 글 { [id]: post } — 내가 올린 글 목록, 알림으로 연 글.
  // 좋아요 · 저장 · 댓글 · 수정 · 삭제가 피드 글과 똑같이 반영되도록 같은 리듀서로 고친다.
  extraPosts: {},
};

const patchPost = (posts, id, fn) => posts.map((p) => (p.id === id ? fn(p) : p));

/** 피드와 피드 밖 글 양쪽에서 같은 글을 함께 고친다 */
const patchEverywhere = (state, id, fn) => ({
  ...state,
  posts: patchPost(state.posts, id, fn),
  extraPosts: state.extraPosts[id] ? { ...state.extraPosts, [id]: fn(state.extraPosts[id]) } : state.extraPosts,
});

const withoutExtra = (extraPosts, id) => {
  if (!extraPosts[id]) return extraPosts;
  const next = { ...extraPosts };
  delete next[id];
  return next;
};

function reducer(state, action) {
  switch (action.type) {
    case 'FEED_LOADING':
      return { ...state, feedStatus: state.posts.length ? state.feedStatus : 'loading', feedError: null };
    case 'FEED_LOADED':
      return { ...state, posts: action.posts, feedStatus: 'ready' };
    case 'FEED_ERROR':
      return { ...state, feedStatus: 'error', feedError: action.error };

    case 'POST_ADDED':
      return { ...state, posts: [action.post, ...state.posts], highlightPostId: action.post.id };
    case 'POST_UPDATED':
      return {
        // 이미 불러온 댓글은 유지
        ...patchEverywhere(state, action.post.id, (p) => ({ ...action.post, comments: p.comments })),
        highlightPostId: action.post.id,
      };
    case 'POST_REMOVED':
      return {
        ...state,
        posts: state.posts.filter((p) => p.id !== action.id),
        extraPosts: withoutExtra(state.extraPosts, action.id),
      };
    case 'USER_BLOCKED':
      return {
        ...state,
        posts: state.posts.filter((p) => p.userId !== action.userId),
        extraPosts: Object.fromEntries(Object.entries(state.extraPosts).filter(([, p]) => p.userId !== action.userId)),
      };
    case 'POST_PATCH':
      return patchEverywhere(state, action.id, (p) => ({ ...p, ...action.patch }));
    case 'COMMENTS_LOADED':
      return patchEverywhere(state, action.id, (p) => ({ ...p, comments: action.comments, commentCount: action.comments.length }));
    case 'COMMENT_ADDED':
      return patchEverywhere(state, action.id, (p) => ({
        ...p,
        comments: [...(p.comments ?? []), action.comment],
        commentCount: p.commentCount + 1,
      }));
    case 'EXTRA_POSTS_SET':
      return { ...state, extraPosts: { ...state.extraPosts, ...Object.fromEntries(action.posts.map((p) => [p.id, p])) } };
    case 'EXTRA_POSTS_RESET':
      return { ...state, extraPosts: {} };

    case 'SHELF_LOADING':
      return { ...state, shelfStatus: 'loading', shelfError: null };
    case 'SHELF_LOADED':
      return {
        ...state,
        books: action.books,
        shelves: action.shelves,
        selectedShelfId: validShelfId(action.shelves, state.selectedShelfId),
        shelfStatus: 'ready',
      };
    case 'SHELF_ERROR':
      return { ...state, shelfStatus: 'error', shelfError: action.error };
    case 'SHELF_RESET':
      return { ...state, books: [], shelves: [], selectedShelfId: null, shelfStatus: 'guest', shelfError: null, highlightBookId: null };
    case 'SHELVES_SET':
      return { ...state, shelves: action.shelves, selectedShelfId: validShelfId(action.shelves, action.select ?? state.selectedShelfId) };
    case 'SHELF_SELECT':
      return { ...state, selectedShelfId: validShelfId(state.shelves, action.id) };
    case 'BOOK_UPSERT': {
      const exists = state.books.some((b) => b.id === action.book.id);
      return {
        ...state,
        books: exists ? state.books.map((b) => (b.id === action.book.id ? action.book : b)) : [action.book, ...state.books],
        selectedShelfId: validShelfId(state.shelves, action.book.shelfId ?? state.selectedShelfId), // 저장한 책이 있는 책장을 보여준다
        highlightBookId: action.book.id,
        highlightBookIsNew: action.isNew,
      };
    }
    case 'BOOKS_REORDERED': {
      // ids 순서대로 위치를 다시 매긴다 (낙관적 반영 — 서버 저장 실패 시 책장을 다시 불러옴)
      const rank = new Map(action.ids.map((id, i) => [id, i]));
      return { ...state, books: state.books.map((b) => ({ ...b, shelfOrder: rank.get(b.id) ?? b.shelfOrder })) };
    }
    case 'BOOK_PATCHED': // 강조 없이 한 권만 교체 (보관·꺼내기)
      return { ...state, books: state.books.map((b) => (b.id === action.book.id ? action.book : b)) };
    case 'BOOK_REMOVED':
      return { ...state, books: state.books.filter((b) => b.id !== action.id) };
    case 'HIGHLIGHT_BOOK': {
      const shelfId = state.books.find((b) => b.id === action.id)?.shelfId;
      return {
        ...state,
        selectedShelfId: validShelfId(state.shelves, shelfId ?? state.selectedShelfId),
        highlightBookId: action.id,
        highlightBookIsNew: action.isNew,
      };
    }

    case 'CLEAR_HIGHLIGHT':
      return { ...state, highlightPostId: null, highlightBookId: null, highlightBookIsNew: false };

    default:
      throw new Error(`알 수 없는 액션: ${action.type}`);
  }
}

const AppDataContext = createContext(null);

export function AppDataProvider({ children }) {
  const { user, status: authStatus } = useAuth();
  const [state, dispatch] = useReducer(reducer, initialState);
  const userId = user?.userId ?? null;

  // 계정이 빠르게 바뀔 때 늦게 도착한 이전 계정의 응답을 버리기 위한 요청 번호
  const feedSeq = useRef(0);
  const shelfSeq = useRef(0);

  const loadFeed = useCallback(async () => {
    const seq = ++feedSeq.current;
    dispatch({ type: 'FEED_LOADING' });
    try {
      const page = await quotesApi.fetchFeed();
      if (seq === feedSeq.current) dispatch({ type: 'FEED_LOADED', posts: page.content.map(mapQuote) });
    } catch (error) {
      if (seq === feedSeq.current) dispatch({ type: 'FEED_ERROR', error });
    }
  }, []);

  // 책장 목록 → 책 순서로 부른다 (서버가 첫 책장을 만들고 책을 채워 넣으므로 동시에 부르지 않는다)
  const fetchShelfData = useCallback(async (seq) => {
    const shelves = await booksApi.fetchShelves();
    const books = await booksApi.fetchShelf();
    if (seq === shelfSeq.current) dispatch({ type: 'SHELF_LOADED', shelves: shelves.map(mapBookshelf), books: books.map(mapShelfBook) });
  }, []);

  const loadShelf = useCallback(async () => {
    const seq = ++shelfSeq.current;
    dispatch({ type: 'SHELF_LOADING' });
    try {
      await fetchShelfData(seq);
    } catch (error) {
      if (seq === shelfSeq.current) dispatch({ type: 'SHELF_ERROR', error });
    }
  }, [fetchShelfData]);

  /** 화면을 깜빡이지 않고 서버 상태로 다시 맞춘다 (책장 삭제처럼 여러 책이 한꺼번에 바뀐 뒤) */
  const syncShelf = useCallback(async () => {
    await fetchShelfData(++shelfSeq.current);
  }, [fetchShelfData]);

  // 로그인 상태가 확정되면(복원 중 제외) 계정 기준으로 피드·책장을 다시 불러옴
  useEffect(() => {
    if (authStatus === 'restoring') return;
    loadFeed(); // liked / mine 이 계정마다 다름
    dispatch({ type: 'EXTRA_POSTS_RESET' }); // 이전 계정 기준의 피드 밖 글도 버린다

    if (userId) {
      loadShelf();
    } else {
      shelfSeq.current++; // 진행 중인 이전 계정 요청 무시
      dispatch({ type: 'SHELF_RESET' });
    }
  }, [authStatus, userId, loadFeed, loadShelf]);

  const actions = useMemo(
    () => ({
      reloadFeed: loadFeed,
      reloadShelf: loadShelf,

      /* ── 커뮤니티 ── */
      addPost: async ({ bookTitle, author, quote, tag }) => {
        const res = await quotesApi.createQuote({ bookTitle, author, content: quote, tagName: tag.label });
        dispatch({ type: 'POST_ADDED', post: mapQuote(res) });
      },
      updatePost: async (id, { bookTitle, author, quote, tag }) => {
        const res = await quotesApi.updateQuote(id, { bookTitle, author, content: quote, tagName: tag.label });
        dispatch({ type: 'POST_UPDATED', post: mapQuote(res) });
      },
      deletePost: async (id) => {
        await quotesApi.deleteQuote(id);
        dispatch({ type: 'POST_REMOVED', id });
      },

      /** 신고한 글은 서버도 내 피드에서 빼므로 화면에서도 바로 지운다 */
      reportPost: async (id, reason) => {
        await moderationApi.reportQuote(id, reason);
        dispatch({ type: 'POST_REMOVED', id });
      },
      /** 차단: 그 사람의 글을 바로 지우고, 남은 글의 댓글 수·댓글에서도 빠지도록 피드를 다시 불러온다 */
      blockUser: async (userId) => {
        await moderationApi.blockUser(userId);
        dispatch({ type: 'USER_BLOCKED', userId });
        loadFeed();
      },
      unblockUser: async (userId) => {
        await moderationApi.unblockUser(userId);
        loadFeed();
      },

      /** 낙관적 업데이트: 화면을 먼저 바꾸고, 서버 응답의 실제 숫자로 맞춘다. 실패하면 되돌림 */
      toggleLike: async (post) => {
        const nextLiked = !post.liked;
        dispatch({
          type: 'POST_PATCH',
          id: post.id,
          patch: { liked: nextLiked, likeCount: post.likeCount + (nextLiked ? 1 : -1) },
        });
        try {
          const res = nextLiked ? await quotesApi.likeQuote(post.id) : await quotesApi.unlikeQuote(post.id);
          dispatch({ type: 'POST_PATCH', id: post.id, patch: { liked: res.liked, likeCount: res.likeCount } });
        } catch (error) {
          dispatch({ type: 'POST_PATCH', id: post.id, patch: { liked: post.liked, likeCount: post.likeCount } });
          throw error;
        }
      },

      /** 북마크(저장)도 좋아요처럼 낙관적으로 바꾸고, 실패하면 되돌린다 */
      toggleBookmark: async (post) => {
        const next = !post.bookmarked;
        dispatch({ type: 'POST_PATCH', id: post.id, patch: { bookmarked: next } });
        try {
          const res = next ? await quotesApi.bookmarkQuote(post.id) : await quotesApi.unbookmarkQuote(post.id);
          dispatch({ type: 'POST_PATCH', id: post.id, patch: { bookmarked: res.bookmarked } });
        } catch (error) {
          dispatch({ type: 'POST_PATCH', id: post.id, patch: { bookmarked: post.bookmarked } });
          throw error;
        }
      },
      /** 프로필의 "내 활동" 에서 좋아요·저장을 취소했을 때 피드에 이미 떠 있는 글의 상태도 맞춘다 */
      patchFeedPost: (id, patch) => dispatch({ type: 'POST_PATCH', id, patch }),
      /** 피드 밖에서 보여 줄 글을 맡긴다 (화면용 모양, mapQuote 결과). 같은 id 는 새 값으로 바뀐다 */
      showPostsOutsideFeed: (posts) => dispatch({ type: 'EXTRA_POSTS_SET', posts }),

      loadComments: async (postId) => {
        const list = await quotesApi.fetchComments(postId);
        dispatch({ type: 'COMMENTS_LOADED', id: postId, comments: list.map(mapComment) });
      },
      addComment: async (postId, text) => {
        const res = await quotesApi.createComment(postId, text);
        dispatch({ type: 'COMMENT_ADDED', id: postId, comment: mapComment(res) });
      },

      /* ── 내 책장 ── */
      addBook: async (book) => {
        const res = await booksApi.addShelfBook(book);
        dispatch({ type: 'BOOK_UPSERT', book: mapShelfBook(res), isNew: true });
      },
      updateBook: async (id, book) => {
        const res = await booksApi.updateShelfBook(id, book);
        dispatch({ type: 'BOOK_UPSERT', book: mapShelfBook(res), isNew: false });
      },
      /** 책장 순서 변경: 화면에 먼저 반영하고 서버에 저장, 실패하면 서버 순서로 되돌린다 */
      reorderBooks: async (ids, shelfId) => {
        dispatch({ type: 'BOOKS_REORDERED', ids });
        try {
          await booksApi.reorderShelf(ids, shelfId);
        } catch (err) {
          await loadShelf();
          throw err;
        }
      },
      /* ── 책장 여러 개 ── */
      selectShelf: (id) => dispatch({ type: 'SHELF_SELECT', id }),
      createShelf: async () => {
        const created = await booksApi.createShelf();
        const shelves = await booksApi.fetchShelves();
        dispatch({ type: 'SHELVES_SET', shelves: shelves.map(mapBookshelf), select: created.shelfId });
        return created.name;
      },
      renameShelf: async (id, name) => {
        await booksApi.renameShelf(id, name);
        const shelves = await booksApi.fetchShelves();
        dispatch({ type: 'SHELVES_SET', shelves: shelves.map(mapBookshelf) });
      },
      deleteShelf: async (id) => {
        await booksApi.deleteShelf(id);
        await syncShelf(); // 그 책장의 책이 첫 번째 책장으로 옮겨졌으니 서버 상태로 맞춘다
      },
      moveBook: async (id, shelfId) => {
        const res = await booksApi.moveShelfBook(id, shelfId);
        dispatch({ type: 'BOOK_PATCHED', book: mapShelfBook(res) });
      },

      /** 기존 책을 예스24 책 정보로 한꺼번에 연결하고, 바뀐 표지·책등을 반영하려고 책장을 다시 맞춘다 */
      linkYes24: async () => {
        const result = await booksApi.linkYes24Books();
        await syncShelf();
        return result;
      },

      archiveBook: async (id) => {
        const res = await booksApi.archiveShelfBook(id);
        dispatch({ type: 'BOOK_PATCHED', book: mapShelfBook(res) });
      },
      unarchiveBook: async (id, shelfId) => {
        const res = await booksApi.unarchiveShelfBook(id, shelfId);
        dispatch({ type: 'BOOK_PATCHED', book: mapShelfBook(res) });
      },
      deleteBook: async (id) => {
        await booksApi.deleteShelfBook(id);
        dispatch({ type: 'BOOK_REMOVED', id });
      },
      /** 완독 인증 후: 서버 책장을 다시 불러와 ✓ 배지를 반영하고 그 책을 강조 */
      afterCertified: async (completionId, wasOnShelf) => {
        await loadShelf();
        dispatch({ type: 'HIGHLIGHT_BOOK', id: completionId, isNew: !wasOnShelf });
      },

      clearHighlight: () => dispatch({ type: 'CLEAR_HIGHLIGHT' }),
    }),
    [loadFeed, loadShelf, syncShelf]
  );

  const value = useMemo(
    () => ({
      ...state,
      ...actions,
      /** 글 하나 — 피드에 있으면 피드 글, 없으면 피드 밖에 맡긴 글 (없으면 undefined) */
      findPost: (id) => state.posts.find((p) => p.id === id) ?? state.extraPosts[id],
    }),
    [state, actions]
  );

  return <AppDataContext.Provider value={value}>{children}</AppDataContext.Provider>;
}

export function useAppData() {
  const ctx = useContext(AppDataContext);
  if (!ctx) throw new Error('useAppData 는 AppDataProvider 안에서만 사용할 수 있습니다.');
  return ctx;
}
