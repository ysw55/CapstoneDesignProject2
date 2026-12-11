import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import styled from 'styled-components';
import { Bell, PenLine, RefreshCw, Search, SearchX } from 'lucide-react';
import ScreenHeader from '../components/common/ScreenHeader';
import { IconButton } from '../components/common/IconButton';
import Toast from '../components/common/Toast';
import { ConfirmDialog } from '../components/common/Modal';
import QuoteCard from '../components/feed/QuoteCard';
import ReportBlockSheet from '../components/feed/ReportBlockSheet';
import RecordSheet from '../components/record/RecordSheet';
import LoadingScreen from '../components/common/LoadingScreen';
import EmptyState from '../components/common/EmptyState';
import Button from '../components/common/Button';
import { useAppData } from '../context/AppDataContext';
import { useAuth } from '../context/AuthContext';
import useFlashToast from '../hooks/useFlashToast';
import NotificationSheet from '../components/notification/NotificationSheet';
import { BottomSheet } from '../components/common/Modal';
import { mapQuote } from '../context/AppDataContext';
import { fetchUnreadCount } from '../api/notifications';
import { fetchQuote, searchQuotes, SEARCH_TYPES } from '../api/quotes';
import FeedSearchBar, { searchLabelOf } from '../components/feed/FeedSearchBar';

/** 읽지 않은 알림 수를 다시 확인하는 간격 */
const UNREAD_POLL_MS = 60_000;

const prefersReducedMotion = () => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;

/** 입력을 멈추고 이만큼 지나면 검색해요 (Enter 를 누르면 바로) */
const SEARCH_DEBOUNCE_MS = 400;
const SEARCH_PAGE_SIZE = 20;
const SEARCH_IDLE = { status: 'idle', ids: [], total: 0, page: 0, last: true, error: null };

const ALL = '전체';
const tagKey = (tag) => `${tag.emoji} ${tag.label}`;

export default function CommunityPage() {
  const navigate = useNavigate();
  const { posts, feedStatus, feedError, reloadFeed, highlightPostId, deletePost, clearHighlight, findPost, showPostsOutsideFeed } =
    useAppData();
  const { isLoggedIn, openLogin, user } = useAuth();
  const [activeTag, setActiveTag] = useState(ALL);
  const [sheetOpen, setSheetOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [moreTarget, setMoreTarget] = useState(null); // 신고·차단 시트를 연 글
  const [toast, showToast] = useFlashToast(clearHighlight);
  const [notiOpen, setNotiOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [focus, setFocus] = useState(null); // 알림에서 온 글: { id, comments: 댓글 창 열기 신호 }
  const [focusedPost, setFocusedPost] = useState(null); // 피드에 없는 글은 시트로

  // ── 검색 ── 결과 글은 피드 밖 글로 맡겨 두고(showPostsOutsideFeed) id 만 들고 있어요.
  // 그래서 좋아요 · 저장 · 댓글 · 삭제 · 차단이 피드 글과 똑같이 바로 반영돼요.
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchType, setSearchType] = useState(SEARCH_TYPES.BOOK_TITLE);
  const [query, setQuery] = useState(''); // 입력창에 적힌 글자
  const [keyword, setKeyword] = useState(''); // 실제로 검색한 검색어 (앞뒤 공백 제거)
  const [search, setSearch] = useState(SEARCH_IDLE);
  const searchSeq = useRef(0); // 늦게 도착한 이전 검색 응답은 버려요

  // 읽지 않은 알림 수: 들어올 때 · 화면으로 돌아올 때 · 1분마다
  const refreshUnread = useCallback(() => {
    if (!isLoggedIn) return;
    fetchUnreadCount()
      .then((r) => setUnreadCount(r.unreadCount))
      .catch(() => {});
  }, [isLoggedIn]);

  useEffect(() => {
    if (!isLoggedIn) {
      setUnreadCount(0);
      return undefined;
    }
    refreshUnread();
    const timer = setInterval(refreshUnread, UNREAD_POLL_MS);
    const onVisible = () => document.visibilityState === 'visible' && refreshUnread();
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [isLoggedIn, refreshUnread]);

  // 알림 버튼: 비로그인이면 로그인 시트부터
  const handleBell = () => (isLoggedIn ? setNotiOpen(true) : openLogin());

  // 알림을 누르면: 글이 피드에 있으면 그 위치로(댓글 알림이면 댓글 창까지), 없으면 글을 불러와 시트로
  const openNotification = async (n) => {
    setNotiOpen(false);
    if (!n.targetQuoteId) return;
    closeSearch(); // 검색 결과 대신 피드에서 그 글을 찾아 보여 줘요
    const wantComments = n.type === 'COMMENT' ? Date.now() : 0;
    if (posts.some((p) => p.id === n.targetQuoteId)) {
      setActiveTag(ALL);
      setFocus({ id: n.targetQuoteId, comments: wantComments });
      return;
    }
    try {
      const post = mapQuote(await fetchQuote(n.targetQuoteId));
      showPostsOutsideFeed([post]); // 좋아요 · 댓글이 피드 글처럼 바로 반영되도록 맡겨 둔다
      setFocusedPost({ id: post.id, comments: wantComments });
    } catch (err) {
      showToast(err?.status === 404 ? '삭제된 글이에요.' : err?.message || '글을 불러오지 못했어요.');
    }
  };

  // 포커스한 글로 스크롤 (시트가 닫히고 '전체' 탭으로 바뀐 다음 프레임에)
  useEffect(() => {
    if (!focus) return undefined;
    const frame = requestAnimationFrame(() => {
      document.getElementById(`post-${focus.id}`)?.scrollIntoView({
        behavior: prefersReducedMotion() ? 'auto' : 'smooth',
        block: 'center',
      });
    });
    const timer = setTimeout(() => setFocus((f) => (f === focus ? { ...f, done: true } : f)), 2400);
    return () => {
      cancelAnimationFrame(frame);
      clearTimeout(timer);
    };
  }, [focus]);

  // 피드에 있는 상황 태그를 중복 없이 뽑아 필터 칩으로 사용
  const tags = useMemo(() => [ALL, ...new Set(posts.map((p) => tagKey(p.tag)))], [posts]);
  // 글이 지워져 선택된 태그가 사라지면 '전체'로
  const currentTag = tags.includes(activeTag) ? activeTag : ALL;
  const visiblePosts = currentTag === ALL ? posts : posts.filter((p) => tagKey(p.tag) === currentTag);
  // 검색할 때는 고른 상황 태그도 함께 서버에 보내요 (태그 AND 검색어)
  const currentTagId = currentTag === ALL ? null : posts.find((p) => tagKey(p.tag) === currentTag)?.tagId ?? null;

  // 입력을 잠깐 멈추면 검색해요
  useEffect(() => {
    const timer = setTimeout(() => setKeyword(query.trim()), SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [query]);

  const runSearch = useCallback(
    async (page) => {
      const seq = ++searchSeq.current;
      setSearch((prev) => (page === 0 ? { ...SEARCH_IDLE, status: 'loading' } : { ...prev, status: 'loading-more' }));
      try {
        const res = await searchQuotes({ searchType, keyword, tagId: currentTagId, page, size: SEARCH_PAGE_SIZE });
        if (seq !== searchSeq.current) return;
        const found = res.content.map(mapQuote);
        showPostsOutsideFeed(found);
        const ids = found.map((p) => p.id);
        setSearch((prev) => ({
          status: 'ready',
          ids: page === 0 ? ids : [...prev.ids, ...ids.filter((id) => !prev.ids.includes(id))],
          total: res.totalElements,
          page: res.pageNumber,
          last: res.last,
          error: null,
        }));
      } catch (error) {
        if (seq === searchSeq.current) setSearch((prev) => ({ ...prev, status: 'error', error }));
      }
    },
    [searchType, keyword, currentTagId, showPostsOutsideFeed]
  );

  // 검색어 · 기준 · 상황 태그가 바뀌거나 계정이 바뀌면(좋아요 표시가 달라져요) 처음부터 다시 찾아요
  const searching = searchOpen && keyword !== '';
  const userId = user?.userId ?? null;
  useEffect(() => {
    if (!searching) {
      searchSeq.current++;
      setSearch(SEARCH_IDLE);
      return;
    }
    runSearch(0);
  }, [searching, runSearch, userId]);

  const openSearch = () => setSearchOpen(true);
  const closeSearch = () => {
    setSearchOpen(false);
    setQuery('');
    setKeyword('');
  };
  const toggleSearch = () => (searchOpen ? closeSearch() : openSearch());
  // 지워진 글 · 차단한 사람의 글은 결과에서 바로 빠져요
  const searchPosts = search.ids.map(findPost).filter(Boolean);
  const searchTotal = Math.max(search.total - (search.ids.length - searchPosts.length), 0);

  const confirmDelete = async () => {
    const target = deleteTarget;
    setDeleteTarget(null);
    try {
      await deletePost(target.id);
      showToast('글을 삭제했어요');
    } catch (err) {
      showToast(err.message);
    }
  };

  // 기록하기: 비로그인이면 로그인 시트부터
  const handleRecord = () => (isLoggedIn ? setSheetOpen(true) : openLogin());

  return (
    <>
      <ScreenHeader
        title="흔적"
        subtitle="오늘, 누군가의 마음에 남은 한 문장"
        right={
          <HeaderActions>
            <SearchToggle
              aria-label={searchOpen ? '검색 닫기' : '검색'}
              aria-expanded={searchOpen}
              aria-controls="community-search"
              $active={searchOpen}
              onClick={toggleSearch}
            >
              <Search size={22} strokeWidth={1.8} />
            </SearchToggle>
            <BellWrap>
              <IconButton
                aria-label={unreadCount > 0 ? `알림, 읽지 않은 알림 ${unreadCount}개` : '알림'}
                aria-haspopup="dialog"
                onClick={handleBell}
              >
                <Bell size={22} strokeWidth={1.8} />
              </IconButton>
              {unreadCount > 0 && <UnreadBadge aria-hidden>{unreadCount > 99 ? '99+' : unreadCount}</UnreadBadge>}
            </BellWrap>
          </HeaderActions>
        }
      />

      {searchOpen && (
        <FeedSearchBar
          id="community-search"
          searchType={searchType}
          onSearchTypeChange={setSearchType}
          query={query}
          onQueryChange={setQuery}
          onSubmit={() => setKeyword(query.trim())}
          onClose={closeSearch}
        />
      )}

      <ChipScroller role="tablist" aria-label="상황 태그">
        {tags.map((tag) => (
          <Chip
            key={tag}
            type="button"
            role="tab"
            aria-selected={currentTag === tag}
            $active={currentTag === tag}
            onClick={() => setActiveTag(tag)}
          >
            {tag}
          </Chip>
        ))}
      </ChipScroller>

      {searching ? (
        <section aria-label="검색 결과" aria-busy={search.status === 'loading'}>
          {search.status === 'loading' && <LoadingScreen inline message="문장을 찾는 중…" />}
          {search.status === 'error' && (
            <EmptyState
              icon={RefreshCw}
              title="검색하지 못했어요"
              description={search.error?.message}
              action={
                <Button $variant="secondary" onClick={() => runSearch(0)}>
                  다시 시도
                </Button>
              }
            />
          )}
          {search.status !== 'loading' && search.status !== 'error' && (
            <>
              <SearchSummary role="status">
                <strong>‘{keyword}’</strong> ({searchLabelOf(searchType)}
                {currentTag !== ALL && ` · ${currentTag}`}) 검색 결과 <strong>{searchTotal}</strong>건
              </SearchSummary>
              {searchPosts.length === 0 ? (
                <EmptyState
                  icon={SearchX}
                  title="일치하는 문장을 찾지 못했어요"
                  description={'다른 검색어나 기준으로\n다시 찾아보세요.'}
                />
              ) : (
                <Feed>
                  {searchPosts.map((post) => (
                    <li key={post.id}>
                      <QuoteCard
                        post={post}
                        onEdit={(p) => navigate(`/posts/${p.id}/edit`)}
                        onDelete={setDeleteTarget}
                        onMore={setMoreTarget}
                      />
                    </li>
                  ))}
                  {!search.last && (
                    <MoreItem>
                      <Button
                        $variant="secondary"
                        disabled={search.status === 'loading-more'}
                        onClick={() => runSearch(search.page + 1)}
                      >
                        {search.status === 'loading-more' ? '불러오는 중…' : '더 보기'}
                      </Button>
                    </MoreItem>
                  )}
                </Feed>
              )}
            </>
          )}
        </section>
      ) : (
        <>
        {feedStatus === 'loading' && <LoadingScreen inline message="피드를 불러오는 중…" />}
        {feedStatus === 'error' && (
          <EmptyState
            icon={RefreshCw}
            title="피드를 불러오지 못했어요"
            description={feedError?.message}
            action={
              <Button $variant="secondary" onClick={reloadFeed}>
                다시 시도
              </Button>
            }
          />
        )}

        <Feed>
          {visiblePosts.map((post) => (
            <li key={post.id}>
              <QuoteCard
                post={post}
                highlight={post.id === highlightPostId || (focus?.id === post.id && !focus.done)}
                openCommentsSignal={focus?.id === post.id ? focus.comments : 0}
                onEdit={(p) => navigate(`/posts/${p.id}/edit`)}
                onDelete={setDeleteTarget}
                onMore={setMoreTarget}
              />
            </li>
          ))}
          {feedStatus === 'ready' && visiblePosts.length === 0 && <EmptyFeed>아직 공유된 문장이 없어요. 첫 문장을 남겨 보세요!</EmptyFeed>}
        </Feed>
        </>
      )}

      {toast ? (
        <Toast key={toast.key} message={toast.message} />
      ) : (
        <Fab type="button" aria-label="기록하기" aria-haspopup="dialog" onClick={handleRecord}>
          <PenLine size={20} strokeWidth={2} aria-hidden />
          기록하기
        </Fab>
      )}

      <RecordSheet open={sheetOpen} onClose={() => setSheetOpen(false)} />

      <NotificationSheet
        open={notiOpen}
        onClose={() => {
          setNotiOpen(false);
          refreshUnread();
        }}
        onOpenNotification={openNotification}
        onUnreadChange={setUnreadCount}
      />

      {/* 피드에 없는 글(오래된 글 등)을 알림에서 열었을 때 */}
      <BottomSheet open={Boolean(focusedPost)} onClose={() => setFocusedPost(null)} title="알림 받은 글">
        {focusedPost && findPost(focusedPost.id) && (
          <QuoteCard
            post={findPost(focusedPost.id)}
            openCommentsSignal={focusedPost.comments}
            onEdit={(p) => navigate(`/posts/${p.id}/edit`)}
            onDelete={(p) => {
              setFocusedPost(null);
              setDeleteTarget(p);
            }}
            onMore={(p) => {
              setFocusedPost(null);
              setMoreTarget(p);
            }}
          />
        )}
      </BottomSheet>

      <ReportBlockSheet post={moreTarget} onClose={() => setMoreTarget(null)} onDone={showToast} />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="이 글을 삭제할까요?"
        message={'삭제한 글과 댓글은 되돌릴 수 없어요.'}
        confirmLabel="삭제"
        onConfirm={confirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </>
  );
}

/* 검색 · 알림 버튼을 나란히 — 둘 다 같은 44px 아이콘 버튼 */
const HeaderActions = styled.div`
  display: flex;
  align-items: center;
`;

/* IconButton 은 화면 끝에 맞추려고 오른쪽 여백을 당겨 두었는데, 알림 버튼과 겹치지 않게 되돌려요 */
const SearchToggle = styled(IconButton)`
  margin-right: 0;
  color: ${({ $active, theme }) => ($active ? theme.colors.accent : 'inherit')};
  background: ${({ $active, theme }) => ($active ? theme.colors.accentSoft : 'transparent')};
`;

const SearchSummary = styled.p`
  padding: ${({ theme }) => `0 ${theme.layout.gutter} ${theme.space(3)}`};
  font-size: ${({ theme }) => theme.fontSize.sm};
  color: ${({ theme }) => theme.colors.textSecondary};
  word-break: keep-all;

  strong {
    font-weight: 700;
    color: ${({ theme }) => theme.colors.textPrimary};
  }
`;

const MoreItem = styled.li`
  display: flex;
  justify-content: center;
  padding-top: ${({ theme }) => theme.space(2)};
`;

const BellWrap = styled.div`
  position: relative;
`;

/* 읽지 않은 알림 수 — 알림 아이콘 오른쪽 위 */
const UnreadBadge = styled.span`
  position: absolute;
  top: 6px;
  right: 4px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border: 2px solid ${({ theme }) => theme.colors.background};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: 10px;
  font-weight: 800;
  line-height: 14px;
  text-align: center;
  color: ${({ theme }) => theme.colors.onAccent};
  background: ${({ theme }) => theme.colors.accent};
  pointer-events: none;
`;

const ChipScroller = styled.div`
  display: flex;
  gap: ${({ theme }) => theme.space(2)};
  padding: ${({ theme }) => `0 ${theme.layout.gutter} ${theme.space(4)}`};
  overflow-x: auto;
  scrollbar-width: none;

  &::-webkit-scrollbar {
    display: none;
  }
`;

const Chip = styled.button`
  flex-shrink: 0;
  height: 36px;
  padding: 0 14px;
  border: 1px solid ${({ $active, theme }) => ($active ? theme.colors.textPrimary : theme.colors.border)};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 600;
  white-space: nowrap;
  color: ${({ $active, theme }) => ($active ? theme.colors.background : theme.colors.textSecondary)};
  background: ${({ $active, theme }) => ($active ? theme.colors.textPrimary : theme.colors.surface)};
  transition:
    background ${({ theme }) => theme.motion.fast},
    color ${({ theme }) => theme.motion.fast},
    transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: scale(0.95);
  }
`;

const Feed = styled.ul`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};
  padding: 0 ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(20)};
`;

const EmptyFeed = styled.li`
  padding: ${({ theme }) => theme.space(16)} 0;
  text-align: center;
  font-size: 14px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;

/* 탭 바 위에 떠 있는 글쓰기 버튼. 데스크톱에서도 430px 프레임 안쪽에 붙는다. */
const Fab = styled.button`
  position: fixed;
  z-index: 90;
  right: max(20px, calc((100vw - ${({ theme }) => theme.layout.maxWidth}) / 2 + 20px));
  bottom: calc(${({ theme }) => theme.layout.tabBarHeight} + env(safe-area-inset-bottom, 0px) + 16px);
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 52px;
  padding: 0 20px 0 18px;
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: ${({ theme }) => theme.fontSize.md};
  font-weight: 700;
  color: ${({ theme }) => theme.colors.onAccent};
  background: ${({ theme }) => theme.colors.accent};
  box-shadow: 0 8px 24px -6px rgba(27, 77, 62, 0.5);
  transition: transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: scale(0.95);
    background: ${({ theme }) => theme.colors.accentPressed};
  }
`;
