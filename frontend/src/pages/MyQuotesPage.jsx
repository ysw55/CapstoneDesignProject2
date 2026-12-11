import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import styled from 'styled-components';
import { ChevronLeft, PenLine, RefreshCw } from 'lucide-react';
import EmptyState from '../components/common/EmptyState';
import Button from '../components/common/Button';
import LoadingScreen from '../components/common/LoadingScreen';
import { ConfirmDialog } from '../components/common/Modal';
import Toast from '../components/common/Toast';
import QuoteCard from '../components/feed/QuoteCard';
import { mapQuote, useAppData } from '../context/AppDataContext';
import useFlashToast from '../hooks/useFlashToast';
import { fetchMyQuotes } from '../api/quotes';

const PAGE_SIZE = 20;
const SELF_PATH = '/profile/my-quotes';

/**
 * 프로필 > 내가 올린 글 (/profile/my-quotes) — 로그인 필수(RequireAuth).
 * 내가 커뮤니티에 쓴 문장을 최신순으로 모아 보고, 피드와 같은 카드에서 수정 · 삭제 · 댓글 확인을 해요.
 * 글 내용은 AppDataContext 의 '피드 밖 글'에 맡겨서 좋아요 · 댓글 · 수정이 피드와 똑같이 반영돼요.
 */
export default function MyQuotesPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { findPost, showPostsOutsideFeed, deletePost } = useAppData();
  const [toast, showToast] = useFlashToast();
  // 화면에 보일 글 id 순서와 페이지 정보만 들고, 글 내용은 findPost 로 꺼내 써요
  const [list, setList] = useState({ ids: [], page: 0, last: true, total: 0, status: 'loading', error: null });
  const [loadingMore, setLoadingMore] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const requestSeq = useRef(0); // 늦게 도착한 이전 응답을 버리기 위한 번호

  const load = useCallback(
    async (page) => {
      const seq = ++requestSeq.current;
      try {
        const res = await fetchMyQuotes({ page, size: PAGE_SIZE });
        if (seq !== requestSeq.current) return;
        const posts = res.content.map(mapQuote);
        showPostsOutsideFeed(posts);
        const ids = posts.map((p) => p.id);
        setList((prev) => ({
          ids: page === 0 ? ids : [...prev.ids, ...ids.filter((id) => !prev.ids.includes(id))],
          page: res.pageNumber,
          last: res.last,
          total: res.totalElements,
          status: 'ready',
          error: null,
        }));
      } catch (error) {
        if (seq === requestSeq.current) setList((prev) => ({ ...prev, status: 'error', error }));
        throw error;
      }
    },
    [showPostsOutsideFeed]
  );

  useEffect(() => {
    load(0).catch(() => {});
  }, [load]);

  const reload = () => {
    setList((prev) => ({ ...prev, status: 'loading', error: null }));
    load(0).catch(() => {});
  };

  const loadMore = async () => {
    setLoadingMore(true);
    try {
      await load(list.page + 1);
    } catch (err) {
      showToast(err.message);
    } finally {
      setLoadingMore(false);
    }
  };

  const confirmDelete = async () => {
    const target = deleteTarget;
    setDeleteTarget(null);
    try {
      await deletePost(target.id); // 피드에 떠 있는 같은 글도 함께 사라져요
      setList((prev) => ({ ...prev, ids: prev.ids.filter((id) => id !== target.id), total: Math.max(prev.total - 1, 0) }));
      showToast('글을 삭제했어요');
    } catch (err) {
      showToast(err.message);
    }
  };

  const handleBack = () => (location.key === 'default' ? navigate('/profile', { replace: true }) : navigate(-1));
  const posts = list.ids.map((id) => findPost(id)).filter(Boolean);

  return (
    <>
      <TopBar>
        <IconBtn type="button" aria-label="뒤로 가기" onClick={handleBack}>
          <ChevronLeft size={26} strokeWidth={2} />
        </IconBtn>
        <TopTitle>내가 올린 글</TopTitle>
        <span aria-hidden style={{ width: 44 }} />
      </TopBar>

      {list.status === 'loading' ? (
        <LoadingScreen inline message="불러오는 중…" />
      ) : list.status === 'error' ? (
        <EmptyState
          icon={RefreshCw}
          title="불러오지 못했어요"
          description={list.error?.message}
          action={
            <Button $variant="secondary" onClick={reload}>
              다시 시도
            </Button>
          }
        />
      ) : posts.length === 0 ? (
        <EmptyState
          icon={PenLine}
          title="아직 작성한 문장이 없어요."
          description={'책 속에서 마음에 남은 한 문장을\n커뮤니티에 나눠 보세요.'}
          action={
            <Button $variant="primary" onClick={() => navigate('/posts/new')}>
              첫 문장 남기기
            </Button>
          }
        />
      ) : (
        <>
          <Summary>
            지금까지 <strong>{list.total}</strong>개의 문장을 남겼어요
          </Summary>
          <List>
            {posts.map((post) => (
              <li key={post.id}>
                <QuoteCard
                  post={post}
                  onEdit={(p) => navigate(`/posts/${p.id}/edit`, { state: { returnTo: SELF_PATH } })}
                  onDelete={setDeleteTarget}
                />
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
        </>
      )}

      {toast && <Toast key={toast.key} message={toast.message} />}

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
  font-size: ${({ theme }) => theme.fontSize.lg};
  font-weight: 700;
  letter-spacing: -0.03em;
`;

const Summary = styled.p`
  margin: ${({ theme }) => theme.space(2)} ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(3)};
  font-size: ${({ theme }) => theme.fontSize.sm};
  color: ${({ theme }) => theme.colors.textTertiary};

  strong {
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    color: ${({ theme }) => theme.colors.accent};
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
