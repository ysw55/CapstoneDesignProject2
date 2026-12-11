import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Navigate, useLocation, useNavigate, useParams } from 'react-router-dom';
import styled from 'styled-components';
import { BadgeCheck, ChevronLeft, LibraryBig, MessageSquareQuote, PenLine, RefreshCw, UserX } from 'lucide-react';
import ProfileCard from '../components/profile/ProfileCard';
import { ReadOnlyBookcase, ShelfChip, ShelfTabs } from '../components/book/Bookcase';
import BookDetail from '../components/book/BookDetail';
import QuoteCard from '../components/feed/QuoteCard';
import ReportBlockSheet from '../components/feed/ReportBlockSheet';
import EmptyState from '../components/common/EmptyState';
import Button from '../components/common/Button';
import LoadingScreen from '../components/common/LoadingScreen';
import { BottomSheet } from '../components/common/Modal';
import Toast from '../components/common/Toast';
import { mapQuote, mapShelfBook, useAppData } from '../context/AppDataContext';
import useFlashToast from '../hooks/useFlashToast';
import { fetchUserBooks, fetchUserProfile, fetchUserQuotes } from '../api/users';

const PAGE_SIZE = 20;

const TABS = [
  { key: 'books', label: '책장', icon: LibraryBig },
  { key: 'quotes', label: '남긴 글', icon: MessageSquareQuote },
];

/**
 * 다른 사람 프로필 (/users/:userId) — 피드에서 작성자를 누르면 와요. 비로그인도 볼 수 있어요.
 * 위: 프로필 카드(배경 · 테두리 · 책 완독 테마 배너) + 통계, 아래: 탭으로 '책장'(읽기 전용 호두나무 책장) · '남긴 글'.
 * 내 프로필이면 내 프로필 탭으로 보내요.
 */
export default function UserProfilePage() {
  const { userId } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const [toast, showToast] = useFlashToast();
  const [profile, setProfile] = useState({ status: 'loading', data: null, error: null });
  const [tab, setTab] = useState('books');

  const loadProfile = useCallback(() => {
    setProfile({ status: 'loading', data: null, error: null });
    fetchUserProfile(userId)
      .then((data) => setProfile({ status: 'ready', data, error: null }))
      .catch((error) => setProfile({ status: 'error', data: null, error }));
  }, [userId]);
  useEffect(loadProfile, [loadProfile]);

  const handleBack = () => (location.key === 'default' ? navigate('/', { replace: true }) : navigate(-1));
  const p = profile.data;
  if (p?.mine) return <Navigate to="/profile" replace />;

  return (
    <>
      <TopBar>
        <IconBtn type="button" aria-label="뒤로 가기" onClick={handleBack}>
          <ChevronLeft size={26} strokeWidth={2} />
        </IconBtn>
        <TopTitle>{p ? p.nickname : '프로필'}</TopTitle>
        <span aria-hidden style={{ width: 44 }} />
      </TopBar>

      {profile.status === 'loading' ? (
        <LoadingScreen inline message="프로필을 불러오는 중…" />
      ) : profile.status === 'error' ? (
        <EmptyState
          icon={profile.error?.status === 404 ? UserX : RefreshCw}
          title={profile.error?.status === 404 ? '프로필을 볼 수 없어요' : '불러오지 못했어요'}
          description={profile.error?.status === 404 ? '탈퇴했거나 차단한 사용자예요.' : profile.error?.message}
          action={
            profile.error?.status === 404 ? (
              <Button $variant="secondary" onClick={() => navigate('/')}>
                커뮤니티로 가기
              </Button>
            ) : (
              <Button $variant="secondary" onClick={loadProfile}>
                다시 시도
              </Button>
            )
          }
        />
      ) : (
        <>
          <Content>
            <ProfileCard name={p.nickname} subtitle={p.bio} skin={p.skin} />
            <Stats>
              <Stat>
                <LibraryBig size={18} strokeWidth={2} aria-hidden />
                <StatValue>{p.bookCount}권</StatValue>
                <StatLabel>책장</StatLabel>
              </Stat>
              <Stat>
                <BadgeCheck size={18} strokeWidth={2} aria-hidden />
                <StatValue>{p.certifiedBookCount}권</StatValue>
                <StatLabel>완독 인증</StatLabel>
              </Stat>
              <Stat>
                <PenLine size={18} strokeWidth={2} aria-hidden />
                <StatValue>{p.quoteCount}개</StatValue>
                <StatLabel>남긴 글</StatLabel>
              </Stat>
            </Stats>
          </Content>

          <Tabs role="tablist" aria-label={`${p.nickname}님의 책장과 글`}>
            {TABS.map((t) => (
              <Tab
                key={t.key}
                type="button"
                role="tab"
                aria-selected={tab === t.key}
                $active={tab === t.key}
                onClick={() => setTab(t.key)}
              >
                <t.icon size={16} strokeWidth={2.2} aria-hidden />
                {t.label}
              </Tab>
            ))}
          </Tabs>

          {/* 탭을 바꿔도 불러온 내용이 남도록 둘 다 그려 두고 숨겨요 */}
          <div role="tabpanel" hidden={tab !== 'books'}>
            <UserBookcase userId={userId} nickname={p.nickname} />
          </div>
          <div role="tabpanel" hidden={tab !== 'quotes'}>
            <UserQuotes userId={userId} onToast={showToast} />
          </div>
        </>
      )}

      {toast && <Toast key={toast.key} message={toast.message} />}
    </>
  );
}

/** 읽기 전용 책장: 책장 칩으로 고르고, 책등을 누르면 책 정보 시트 */
function UserBookcase({ userId, nickname }) {
  const [state, setState] = useState({ status: 'loading', shelves: [], books: [], error: null });
  const [shelfId, setShelfId] = useState(null);
  const [detail, setDetail] = useState(null);

  const load = useCallback(() => {
    setState((s) => ({ ...s, status: 'loading', error: null }));
    fetchUserBooks(userId)
      .then((res) => {
        setState({ status: 'ready', shelves: res.shelves, books: res.books.map(mapShelfBook), error: null });
        setShelfId(res.shelves[0]?.shelfId ?? null);
      })
      .catch((error) => setState({ status: 'error', shelves: [], books: [], error }));
  }, [userId]);
  useEffect(load, [load]);

  const shelfBooks = useMemo(() => state.books.filter((b) => b.shelfId === shelfId), [state.books, shelfId]);

  if (state.status === 'loading') return <LoadingScreen inline message="책장을 불러오는 중…" />;
  if (state.status === 'error') {
    return (
      <EmptyState
        icon={RefreshCw}
        title="책장을 불러오지 못했어요"
        description={state.error?.message}
        action={
          <Button $variant="secondary" onClick={load}>
            다시 시도
          </Button>
        }
      />
    );
  }
  if (state.books.length === 0) {
    return <EmptyState icon={LibraryBig} title="아직 책장에 꽂힌 책이 없어요." description={`${nickname}님이 책을 꽂으면 여기에 보여요.`} />;
  }

  return (
    <>
      {state.shelves.length > 1 && (
        <ShelfTabs role="tablist" aria-label={`${nickname}님의 책장`}>
          {state.shelves.map((shelf) => (
            <ShelfChip
              key={shelf.shelfId}
              type="button"
              role="tab"
              aria-selected={shelf.shelfId === shelfId}
              $active={shelf.shelfId === shelfId}
              onClick={() => setShelfId(shelf.shelfId)}
            >
              {shelf.name}
              <em>{shelf.bookCount}</em>
            </ShelfChip>
          ))}
        </ShelfTabs>
      )}
      {shelfBooks.length === 0 ? (
        <EmptyState icon={LibraryBig} title="아직 책장에 꽂힌 책이 없어요." description="다른 책장을 골라 보세요." />
      ) : (
        <ReadOnlyBookcase books={shelfBooks} onSelect={setDetail} />
      )}

      <BottomSheet open={Boolean(detail)} onClose={() => setDetail(null)} title="책 정보">
        {detail && <BookDetail book={detail} />}
      </BottomSheet>
    </>
  );
}

/** 남긴 글: 피드와 같은 카드 (좋아요 · 저장 · 댓글이 피드와 똑같이 반영돼요) */
function UserQuotes({ userId, onToast }) {
  const navigate = useNavigate();
  const { findPost, showPostsOutsideFeed } = useAppData();
  const [list, setList] = useState({ ids: [], page: 0, last: true, total: 0, status: 'loading', error: null });
  const [loadingMore, setLoadingMore] = useState(false);
  const [moreTarget, setMoreTarget] = useState(null); // 신고 · 차단 시트를 연 글
  const seq = useRef(0); // 늦게 도착한 이전 응답을 버리기 위한 번호

  const load = useCallback(
    async (page) => {
      const mySeq = ++seq.current;
      try {
        const res = await fetchUserQuotes(userId, { page, size: PAGE_SIZE });
        if (mySeq !== seq.current) return;
        const posts = res.content.map(mapQuote);
        showPostsOutsideFeed(posts);
        const ids = posts.map((x) => x.id);
        setList((prev) => ({
          ids: page === 0 ? ids : [...prev.ids, ...ids.filter((id) => !prev.ids.includes(id))],
          page: res.pageNumber,
          last: res.last,
          total: res.totalElements,
          status: 'ready',
          error: null,
        }));
      } catch (error) {
        if (mySeq === seq.current) setList((prev) => ({ ...prev, status: 'error', error }));
        throw error;
      }
    },
    [userId, showPostsOutsideFeed]
  );

  useEffect(() => {
    load(0).catch(() => {});
  }, [load]);

  const loadMore = async () => {
    setLoadingMore(true);
    try {
      await load(list.page + 1);
    } catch (err) {
      onToast(err.message);
    } finally {
      setLoadingMore(false);
    }
  };

  // 신고 · 차단하면 맡겨 둔 글에서 빠지므로, 남은 글만 보여요
  const posts = list.ids.map((id) => findPost(id)).filter(Boolean);

  if (list.status === 'loading') return <LoadingScreen inline message="글을 불러오는 중…" />;
  if (list.status === 'error') {
    return (
      <EmptyState
        icon={RefreshCw}
        title="글을 불러오지 못했어요"
        description={list.error?.message}
        action={
          <Button
            $variant="secondary"
            onClick={() => {
              setList((prev) => ({ ...prev, status: 'loading' }));
              load(0).catch(() => {});
            }}
          >
            다시 시도
          </Button>
        }
      />
    );
  }
  if (posts.length === 0) {
    return <EmptyState icon={MessageSquareQuote} title="아직 남긴 문장이 없어요." />;
  }

  return (
    <>
      <List>
        {posts.map((post) => (
          <li key={post.id}>
            <QuoteCard post={post} onEdit={(x) => navigate(`/posts/${x.id}/edit`)} onMore={setMoreTarget} />
          </li>
        ))}
        {!list.last && (
          <MoreWrap>
            <Button $variant="secondary" $block disabled={loadingMore} onClick={loadMore}>
              {loadingMore ? '불러오는 중…' : '더 보기'}
            </Button>
          </MoreWrap>
        )}
      </List>
      <ReportBlockSheet post={moreTarget} onClose={() => setMoreTarget(null)} onDone={onToast} />
    </>
  );
}

const TopBar = styled.header`
  position: sticky;
  top: env(safe-area-inset-top, 0px);
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 ${({ theme }) => theme.space(2)};
  background: ${({ theme }) => theme.colors.background};
`;

const IconBtn = styled.button`
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 50%;

  &:active {
    background: ${({ theme }) => theme.colors.surfaceMuted};
  }
`;

const TopTitle = styled.h1`
  min-width: 0;
  overflow: hidden;
  font-size: ${({ theme }) => theme.fontSize.lg};
  font-weight: 700;
  letter-spacing: -0.03em;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const Content = styled.div`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};
  padding: ${({ theme }) => theme.space(2)} ${({ theme }) => theme.layout.gutter} 0;
`;

const Stats = styled.div`
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: ${({ theme }) => theme.space(2)};
`;

const Stat = styled.div`
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: ${({ theme }) => theme.space(3)};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.backgroundAlt};

  svg {
    margin-bottom: 4px;
    color: ${({ theme }) => theme.colors.accent};
  }
`;

const StatValue = styled.span`
  font-size: ${({ theme }) => theme.fontSize.lg};
  font-weight: 800;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
`;

const StatLabel = styled.span`
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textSecondary};
`;

const Tabs = styled.div`
  display: flex;
  gap: ${({ theme }) => theme.space(1)};
  margin: ${({ theme }) => theme.space(5)} ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(4)};
  padding: 3px;
  border-radius: ${({ theme }) => theme.radius.pill};
  background: ${({ theme }) => theme.colors.surfaceMuted};
`;

const Tab = styled.button`
  display: inline-flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 36px;
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 700;
  color: ${({ $active, theme }) => ($active ? theme.colors.textPrimary : theme.colors.textTertiary)};
  background: ${({ $active, theme }) => ($active ? theme.colors.surface : 'transparent')};
  box-shadow: ${({ $active, theme }) => ($active ? theme.shadow.card : 'none')};
  transition:
    background ${({ theme }) => theme.motion.fast},
    color ${({ theme }) => theme.motion.fast};

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
`;

const List = styled.ul`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};
  padding: 0 ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(8)};
  list-style: none;
`;

const MoreWrap = styled.li`
  margin-top: ${({ theme }) => theme.space(2)};
`;
