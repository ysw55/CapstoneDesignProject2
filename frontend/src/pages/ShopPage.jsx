import React, { useCallback, useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import styled, { keyframes } from 'styled-components';
import { BookOpen, Check, ChevronLeft, Coins, Loader2, RefreshCw, Sparkles } from 'lucide-react';
import ProfileAvatar from '../components/common/ProfileAvatar';
import BookCover from '../components/book/BookCover';
import Button from '../components/common/Button';
import EmptyState from '../components/common/EmptyState';
import LoadingScreen from '../components/common/LoadingScreen';
import { ConfirmDialog } from '../components/common/Modal';
import Toast from '../components/common/Toast';
import { SHOP_SECTIONS } from '../utils/shopItems';
import { useAuth } from '../context/AuthContext';
import useFlashToast from '../hooks/useFlashToast';
import { fetchShop } from '../api/shop';

/**
 * 프로필 > 상점 (/profile/shop) — 로그인 필수(RequireAuth).
 * 메인 상품은 내가 완독 인증한 책의 표지 프로필 테마예요: 포인트로 사면 그때 AI 가 표지를 읽고 테마를 만들고
 * (다른 독자가 먼저 만든 책이면 바로 받고), 프로필 꾸미기 > 책 완독 에서 고를 수 있어요.
 * 아래에는 테두리 장식(utils/shopItems.js)도 그대로 팔아요.
 */
export default function ShopPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, purchaseItem, purchaseBookTheme } = useAuth();
  const [toast, showToast] = useFlashToast();
  const [books, setBooks] = useState({ status: 'loading', items: [], error: null });
  const [buying, setBuying] = useState(null); // 사는 중인 상품 (책 완독 id 또는 테두리 코드)
  const [confirm, setConfirm] = useState(null); // { kind: 'book' | 'frame', item }
  const [justBought, setJustBought] = useState(null); // 방금 산 책 테마 — 바로 적용하러 가는 안내
  const point = user?.rewardPoint ?? 0;

  const loadBooks = useCallback(() => {
    setBooks((b) => ({ ...b, status: 'loading', error: null }));
    fetchShop()
      .then((items) => setBooks({ status: 'ready', items, error: null }))
      .catch((error) => setBooks({ status: 'error', items: [], error }));
  }, []);
  useEffect(loadBooks, [loadBooks]);

  const handleBack = () => (location.key === 'default' ? navigate('/profile', { replace: true }) : navigate(-1));

  const buyBook = async (item) => {
    setBuying(item.bookCompletionId);
    try {
      const { theme } = await purchaseBookTheme(item.bookCompletionId);
      setBooks((b) => ({
        ...b,
        items: b.items.map((i) =>
          i.bookCompletionId === item.bookCompletionId ? { ...i, purchased: true, themeReady: i.themeReady || Boolean(theme?.aiGenerated) } : i
        ),
      }));
      setJustBought({ title: item.bookTitle, generating: Boolean(theme?.generating) });
      showToast(theme?.generating ? `『${item.bookTitle}』 테마를 샀어요! AI가 표지를 읽는 중이에요` : `『${item.bookTitle}』 표지 테마가 생겼어요!`);
    } catch (e) {
      showToast(e?.message || '구매하지 못했어요. 잠시 후 다시 시도해 주세요.');
      if (e?.status === 409) loadBooks(); // 이미 산 책이면 목록을 서버 상태로 맞춰요
    } finally {
      setBuying(null);
    }
  };

  const buyFrame = async (item) => {
    setBuying(item.code);
    try {
      await purchaseItem(item.code);
      showToast(`${item.name}을(를) 샀어요`);
    } catch (e) {
      showToast(e?.message || '구매하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setBuying(null);
    }
  };

  const confirmPurchase = () => {
    const target = confirm;
    setConfirm(null);
    if (target?.kind === 'book') buyBook(target.item);
    if (target?.kind === 'frame') buyFrame(target.item);
  };

  return (
    <>
      <TopBar>
        <IconBtn type="button" aria-label="뒤로 가기" onClick={handleBack}>
          <ChevronLeft size={26} strokeWidth={2} />
        </IconBtn>
        <TopTitle>상점</TopTitle>
        <span aria-hidden style={{ width: 44 }} />
      </TopBar>

      <Balance>
        <Coins size={18} strokeWidth={2} aria-hidden />
        <span>보유 포인트</span>
        <strong>{point.toLocaleString('ko-KR')}P</strong>
      </Balance>

      <Section>
        <h2>완독한 책 표지 테마</h2>
        <Hint>완독 인증하면 50P, 내가 공유한 글이 좋아요를 받으면 1개당 1P가 쌓여요. 모은 포인트로 완독한 책마다 그 책 표지 감성의 프로필 테마(100P)를 만들 수 있어요.</Hint>

        {justBought && (
          <AppliedNotice role="status">
            <Sparkles size={18} strokeWidth={2} aria-hidden />
            <span>
              {justBought.generating
                ? `AI가 『${justBought.title}』 표지를 읽고 있어요. 프로필 꾸미기에서 곧 바뀐 모습을 볼 수 있어요.`
                : `『${justBought.title}』 테마가 준비됐어요.`}
            </span>
            <Owned type="button" onClick={() => navigate('/profile/edit')}>
              적용하러 가기
            </Owned>
          </AppliedNotice>
        )}

        {books.status === 'loading' ? (
          <LoadingScreen inline message="완독한 책을 불러오는 중…" />
        ) : books.status === 'error' ? (
          <EmptyState
            icon={RefreshCw}
            title="불러오지 못했어요"
            description={books.error?.message}
            action={
              <Button $variant="secondary" onClick={loadBooks}>
                다시 시도
              </Button>
            }
          />
        ) : books.items.length === 0 ? (
          <EmptyState
            icon={BookOpen}
            title="완독 인증한 책이 아직 없어요."
            description={'책장에서 완독 인증을 하면\n표지 테마를 만들 수 있어요!'}
            action={
              <Button $variant="primary" onClick={() => navigate('/bookshelf')}>
                책장으로 가기
              </Button>
            }
          />
        ) : (
          <List>
            {books.items.map((item) => {
              const isBuying = buying === item.bookCompletionId;
              const canAfford = point >= item.price;
              return (
                <Item key={item.bookCompletionId}>
                  <CoverWrap>
                    <BookCover title={item.bookTitle} author={item.author} color={item.coverColor} imageUrl={item.coverImageUrl} />
                  </CoverWrap>
                  <ItemText>
                    <strong>{item.bookTitle}</strong>
                    <span>{item.author}</span>
                    <small>
                      {item.purchased
                        ? '프로필 꾸미기 > 책 완독에서 고를 수 있어요'
                        : item.themeReady
                          ? '다른 독자가 만든 테마를 바로 받아요'
                          : 'AI가 표지를 읽고 테마를 만들어요'}
                    </small>
                    {item.purchased ? (
                      <Owned type="button" onClick={() => navigate('/profile/edit')}>
                        <Check size={14} strokeWidth={3} aria-hidden /> 보유 중
                      </Owned>
                    ) : (
                      <Buy
                        type="button"
                        disabled={!canAfford || buying !== null}
                        aria-busy={isBuying}
                        onClick={() => setConfirm({ kind: 'book', item })}
                      >
                        {isBuying ? (
                          <>
                            <Spinner aria-hidden>
                              <Loader2 size={14} strokeWidth={2.4} />
                            </Spinner>
                            만드는 중…
                          </>
                        ) : (
                          `${item.price}P로 테마 만들기`
                        )}
                      </Buy>
                    )}
                    {!item.purchased && !canAfford && <Short>포인트가 {item.price - point}P 모자라요</Short>}
                  </ItemText>
                </Item>
              );
            })}
          </List>
        )}
      </Section>

      {SHOP_SECTIONS.map((section) => (
        <Section key={section.title}>
          <h2>{section.title}</h2>
          <List>
            {section.items.map((item) => {
              const owned = user?.ownedItems?.includes(item.code);
              const canAfford = point >= item.price;
              return (
                <FrameItem key={item.code}>
                  <ProfileAvatar
                    name={user?.username}
                    background={user?.profileBackgroundColor}
                    image={user?.profileImage}
                    frame={item.code}
                    size={48}
                  />
                  <FrameText>
                    <strong>{item.name}</strong>
                    {item.description && <span>{item.description}</span>}
                  </FrameText>
                  {owned ? (
                    <Owned type="button" onClick={() => navigate('/profile/edit')}>
                      <Check size={14} strokeWidth={3} aria-hidden /> 적용하기
                    </Owned>
                  ) : (
                    <Buy
                      type="button"
                      disabled={!canAfford || buying !== null}
                      onClick={() => setConfirm({ kind: 'frame', item })}
                    >
                      {item.price === 0 ? '0P 교환' : `${item.price}P`}
                    </Buy>
                  )}
                </FrameItem>
              );
            })}
          </List>
        </Section>
      ))}

      <BottomSpace />

      <ConfirmDialog
        open={Boolean(confirm)}
        tone="accent"
        title={
          confirm?.kind === 'book'
            ? `${confirm.item.price}P를 사용해 '${confirm.item.bookTitle}' 표지 프로필 테마를 만들까요?`
            : confirm?.item.price === 0
              ? `${confirm?.item.name}을(를) 0P로 교환할까요?`
              : `${confirm?.item.name}을(를) ${confirm?.item.price}P로 살까요?`
        }
        message={
          confirm?.kind === 'book'
            ? confirm.item.themeReady
              ? '이미 만들어진 테마를 바로 받아요.'
              : 'AI가 표지를 읽고 테마를 만들어요. 조금 걸릴 수 있어요.'
            : '산 장식은 프로필 꾸미기에서 적용할 수 있어요.'
        }
        confirmLabel={confirm?.kind === 'book' ? '만들기' : '사기'}
        onConfirm={confirmPurchase}
        onCancel={() => setConfirm(null)}
      />

      {toast && <Toast key={toast.key} message={toast.message} />}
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

const Balance = styled.div`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
  margin: ${({ theme }) => theme.space(2)} ${({ theme }) => theme.layout.gutter} 0;
  padding: ${({ theme }) => `${theme.space(4)} ${theme.space(4)}`};
  border-radius: ${({ theme }) => theme.radius.md};
  background: ${({ theme }) => theme.colors.surfaceMuted};
  color: ${({ theme }) => theme.colors.textSecondary};
  font-size: ${({ theme }) => theme.fontSize.sm};

  strong {
    margin-left: auto;
    color: ${({ theme }) => theme.colors.textPrimary};
    font-size: ${({ theme }) => theme.fontSize.lg};
  }
`;

const Section = styled.section`
  margin: ${({ theme }) => theme.space(5)} ${({ theme }) => theme.layout.gutter} 0;

  h2 {
    margin-bottom: ${({ theme }) => theme.space(2)};
    font-size: 14px;
    font-weight: 700;
  }
`;

const Hint = styled.p`
  margin: -${({ theme }) => theme.space(1)} 0 ${({ theme }) => theme.space(3)};
  font-size: 12.5px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;

const AppliedNotice = styled.div`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
  margin-bottom: ${({ theme }) => theme.space(3)};
  padding: ${({ theme }) => theme.space(3)};
  border-radius: ${({ theme }) => theme.radius.md};
  background: ${({ theme }) => theme.colors.accentSoft};
  color: ${({ theme }) => theme.colors.accent};
  font-size: 13px;
  font-weight: 600;

  span {
    flex: 1;
    min-width: 0;
    word-break: keep-all;
  }

  svg {
    flex-shrink: 0;
  }
`;

const List = styled.ul`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};
`;

const Item = styled.li`
  display: flex;
  align-items: flex-start;
  gap: ${({ theme }) => theme.space(4)};
  padding: ${({ theme }) => theme.space(4)};
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.surface};
`;

const CoverWrap = styled.div`
  flex-shrink: 0;
  width: 64px;
`;

const ItemText = styled.div`
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  min-width: 0;

  strong {
    font-size: 15px;
    font-weight: 700;
    word-break: keep-all;
  }

  span {
    font-size: 12.5px;
    color: ${({ theme }) => theme.colors.textSecondary};
  }

  small {
    margin: 2px 0 ${({ theme }) => theme.space(2)};
    font-size: 12px;
    color: ${({ theme }) => theme.colors.textTertiary};
  }
`;

const Short = styled.p`
  margin-top: ${({ theme }) => theme.space(1)};
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;

const FrameItem = styled.li`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(4)};
  padding: ${({ theme }) => theme.space(4)};
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.surface};
`;

const FrameText = styled.div`
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;

  strong {
    font-size: 15px;
    font-weight: 700;
  }

  span {
    font-size: 12.5px;
    color: ${({ theme }) => theme.colors.textSecondary};
  }
`;

const pill = ({ theme }) => `
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  gap: 4px;
  height: 36px;
  padding: 0 14px;
  border-radius: ${theme.radius.pill};
  font-size: 13px;
  font-weight: 700;
`;

const Buy = styled.button`
  ${pill}
  color: ${({ theme }) => theme.colors.onAccent};
  background: ${({ theme }) => theme.colors.accent};

  &:disabled {
    opacity: 0.4;
  }

  &[aria-busy='true']:disabled {
    opacity: 0.8;
  }
`;

const Owned = styled.button`
  ${pill}
  color: ${({ theme }) => theme.colors.accent};
  background: ${({ theme }) => theme.colors.accentSoft};
`;

const spin = keyframes`
  to { transform: rotate(360deg); }
`;

const Spinner = styled.span`
  display: inline-flex;
  animation: ${spin} 0.9s linear infinite;

  @media (prefers-reduced-motion: reduce) {
    animation: none;
  }
`;

const BottomSpace = styled.div`
  height: ${({ theme }) => theme.space(8)};
`;
