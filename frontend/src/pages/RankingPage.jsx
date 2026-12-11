import React, { useCallback, useEffect, useRef, useState } from 'react';
import styled, { css, keyframes } from 'styled-components';
import { CalendarDays, ChevronLeft, ChevronRight, Crown, ExternalLink, Heart, Library, RefreshCw, Trophy, Users } from 'lucide-react';
import ScreenHeader from '../components/common/ScreenHeader';
import BookCover from '../components/book/BookCover';
import EmptyState from '../components/common/EmptyState';
import Button from '../components/common/Button';
import Dropdown from '../components/common/Dropdown';
import { fetchBookRanking } from '../api/rankings';
import { formatCount } from '../utils/format';

/* ───────── 랭킹 기준 ───────── */

/** 상단 우측 드롭다운의 선택지 — shortLabel 은 닫혀 있을 때 버튼에 보이는 짧은 이름 */
const RANKING_OPTIONS = [
  { value: 'all', label: '전체 랭킹', shortLabel: '전체', icon: Library, description: '역대 가장 많이 읽고 등록된 책' },
  { value: 'monthly', label: '월간 랭킹', shortLabel: '월간', icon: CalendarDays, description: '이번 달 가장 많이 읽힌 책' },
  { value: 'likes', label: '추천 수 랭킹', shortLabel: '추천 수', icon: Heart, description: '좋아요를 가장 많이 받은 책과 문장' },
];

/** 이번 달 "2026-11" (기기 로컬 시간 = 한국 시간 기준) */
const currentMonth = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
};

/** "2026-11" + delta(개월) → "2026-10" */
const shiftMonth = (month, delta) => {
  const [y, m] = month.split('-').map(Number);
  const d = new Date(y, m - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
};

const monthLabel = (month) => {
  const [y, m] = month.split('-').map(Number);
  return `${y}년 ${m}월`;
};

/** 기준별 설명 · 점수 표시 방법 */
const DESCRIBE = {
  all: {
    caption: '역대 가장 많은 독자가 책장에 꽂은 책',
    score: (n) => `${formatCount(n)}명의 책장에 꽂혀 있어요`,
    unit: (n) => `${formatCount(n)}명`,
    icon: Users,
    empty: { title: '아직 책장에 등록된 책이 없어요', description: '완독한 책을 책장에 꽂으면\n여기에 순위가 나타나요.' },
  },
  monthly: {
    caption: '이 달에 가장 많이 완독한 책', // 월은 옆의 월 선택에 표시
    score: (n, month) => `${monthLabel(month)}에 ${formatCount(n)}명이 완독했어요`,
    unit: (n) => `${formatCount(n)}명`,
    icon: Users,
    empty: { title: '이 달에는 아직 완독 기록이 없어요', description: '지난달 순위를 둘러보거나,\n이번 달 첫 완독을 기록해 보세요.' },
  },
  likes: {
    caption: '독자들의 좋아요를 가장 많이 받은 책과 문장',
    score: (n) => `좋아요 ${formatCount(n)}개를 받았어요`,
    unit: (n) => formatCount(n),
    icon: Heart,
    empty: { title: '아직 좋아요를 받은 글이 없어요', description: '커뮤니티에서 마음에 드는 문장에\n좋아요를 눌러 보세요.' },
  },
};

const cacheKey = (type, month) => (type === 'monthly' ? `monthly|${month}` : type);

export default function RankingPage() {
  const [type, setType] = useState('all');
  const [month, setMonth] = useState(currentMonth);
  // 기준(+월)별로 불러온 결과를 기억 → 같은 기준을 다시 고르면 바로 보여 준다
  const [cache, setCache] = useState({}); // key → { status: 'loading' | 'ready' | 'error', data, error }

  const key = cacheKey(type, month);
  const entry = cache[key];

  const load = useCallback(
    async (force = false) => {
      if (!force && cache[key]?.status === 'ready') return;
      setCache((c) => ({ ...c, [key]: { ...c[key], status: 'loading' } }));
      try {
        const data = await fetchBookRanking({ type, month: type === 'monthly' ? month : undefined });
        setCache((c) => ({ ...c, [key]: { status: 'ready', data } }));
      } catch (error) {
        setCache((c) => ({ ...c, [key]: { status: 'error', error } }));
      }
    },
    // cache 는 이미 불러왔는지 확인용 — 바뀔 때마다 다시 부르지 않도록 key 기준으로만
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [key, type, month]
  );

  useEffect(() => {
    if (!cache[key]) load();
  }, [key, cache, load]);

  // 크게 보여 줄 책 — 기준(+월)과 함께 기억해서, 기준이나 월이 바뀌면 자동으로 1위로 돌아가요
  const [selection, setSelection] = useState(null); // { key, bookId }
  const selectedCardRef = useRef(null);
  const userSelectedRef = useRef(false); // 사용자가 직접 고른 경우에만 화면을 맞춰 스크롤해요

  const describe = DESCRIBE[type];
  const caption = describe.caption;
  const items = entry?.data?.items ?? [];
  const selectedId =
    (selection?.key === key && items.some((i) => i.book.bookId === selection.bookId) && selection.bookId) ||
    items[0]?.book.bookId;
  const isLatestMonth = month >= currentMonth();

  const selectBook = (bookId) => {
    userSelectedRef.current = true;
    setSelection({ key, bookId });
  };

  // 위쪽 카드가 작아지면서 고른 카드가 화면 밖으로 밀려나지 않도록 살짝 맞춰 줘요
  useEffect(() => {
    if (!userSelectedRef.current) return;
    userSelectedRef.current = false;
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    selectedCardRef.current?.scrollIntoView({ block: 'nearest', behavior: reduce ? 'auto' : 'smooth' });
  }, [selectedId]);
  const hasYes24 = items.some((i) => i.book.productUrl || i.book.coverImageUrl);

  return (
    <>
      <ScreenHeader
        title="랭킹"
        subtitle="독자들이 함께 만든 책 순위"
        right={<Dropdown label="랭킹 기준" value={type} options={RANKING_OPTIONS} onChange={setType} />}
      />

      <Controls>
        <CaptionRow>
          <Caption>{caption}</Caption>
          {type === 'monthly' && (
            <MonthStepper aria-label="월 선택">
              <StepButton type="button" aria-label="이전 달" onClick={() => setMonth((m) => shiftMonth(m, -1))}>
                <ChevronLeft size={18} strokeWidth={2.2} />
              </StepButton>
              <MonthText aria-live="polite">{monthLabel(month)}</MonthText>
              <StepButton
                type="button"
                aria-label="다음 달"
                disabled={isLatestMonth}
                onClick={() => setMonth((m) => shiftMonth(m, 1))}
              >
                <ChevronRight size={18} strokeWidth={2.2} />
              </StepButton>
            </MonthStepper>
          )}
        </CaptionRow>
      </Controls>

      {/* key 가 바뀔 때마다 새로 마운트되어 페이드 전환 */}
      <Panel
        key={key}
        aria-label={RANKING_OPTIONS.find((o) => o.value === type).label}
        aria-busy={entry?.status === 'loading'}
      >
        {(!entry || (entry.status === 'loading' && !entry.data)) && <Skeleton />}

        {entry?.status === 'error' && (
          <EmptyState
            icon={RefreshCw}
            title="랭킹을 불러오지 못했어요"
            description={entry.error?.message}
            action={
              <Button $variant="secondary" onClick={() => load(true)}>
                다시 시도
              </Button>
            }
          />
        )}

        {entry?.status === 'ready' && items.length === 0 && (
          <EmptyState
            icon={Trophy}
            title={describe.empty.title}
            description={describe.empty.description}
            action={
              type === 'monthly' && (
                <Button $variant="secondary" onClick={() => setMonth((m) => shiftMonth(m, -1))}>
                  <ChevronLeft size={16} strokeWidth={2.2} aria-hidden />
                  지난달 보기
                </Button>
              )
            }
          />
        )}

        {items.length > 0 && (
          <>
            {/* 순위 순서는 그대로 두고, 고른 책 한 권만 1위 카드 모양으로 크게 보여 줘요 */}
            <List>
              {items.map((item, i) =>
                item.book.bookId === selectedId ? (
                  <SelectedItem key={item.book.bookId} ref={selectedCardRef} aria-current="true">
                    <ChampionCard>
                      <ChampionCover>
                        <BookCover
                          title={item.book.title}
                          author={item.book.author}
                          color="#F8F9FA"
                          size="lg"
                          imageUrl={item.book.coverImageUrl}
                        />
                      </ChampionCover>
                      <ChampionInfo>
                        <ChampionBadge>
                          <Crown size={14} strokeWidth={2.4} fill="currentColor" aria-hidden />
                          {item.rank}위
                        </ChampionBadge>
                        <ChampionTitle>{item.book.title}</ChampionTitle>
                        <ChampionAuthor>{item.book.author}</ChampionAuthor>
                        <ChampionScore>
                          <describe.icon size={14} strokeWidth={2.2} aria-hidden />
                          {describe.score(item.score, month)}
                        </ChampionScore>
                        {item.book.productUrl && (
                          <Yes24Link
                            href={item.book.productUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            onClick={(e) => e.stopPropagation()}
                            onKeyDown={(e) => e.stopPropagation()}
                          >
                            예스24에서 보기
                            <ExternalLink size={12} strokeWidth={2.2} aria-hidden />
                          </Yes24Link>
                        )}
                      </ChampionInfo>
                    </ChampionCard>

                    {/* 추천 수 기준: 그 책의 대표 문장을 함께 */}
                    {type === 'likes' && item.topQuote && (
                      <ChampionQuote>
                        <QuoteText>{item.topQuote.content}</QuoteText>
                        <QuoteMeta>
                          {item.topQuote.username}
                          <span>
                            <Heart size={12} strokeWidth={2.4} fill="currentColor" aria-hidden />
                            {formatCount(item.topQuote.likeCount)}
                          </span>
                        </QuoteMeta>
                      </ChampionQuote>
                    )}
                  </SelectedItem>
                ) : (
                  <Row
                    key={item.book.bookId}
                    role="button"
                    tabIndex={0}
                    aria-label={`${item.rank}위 ${item.book.title} 크게 보기`}
                    onClick={() => selectBook(item.book.bookId)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        selectBook(item.book.bookId);
                      }
                    }}
                    style={{ animationDelay: `${Math.min(i, 8) * 30}ms` }}
                  >
                    <RankNumber $top={item.rank <= 3}>{item.rank}</RankNumber>
                    <BookCover
                      title={item.book.title}
                      color="#E9ECEF"
                      size="sm"
                      imageUrl={item.book.coverImageUrl}
                    />
                    <RowText>
                      <RowTitle>{item.book.title}</RowTitle>
                      {type === 'likes' && item.topQuote ? (
                        <RowQuote>“{item.topQuote.content}”</RowQuote>
                      ) : (
                        <RowSub>{item.book.author}</RowSub>
                      )}
                    </RowText>
                    <Score aria-label={describe.score(item.score, month)}>
                      <describe.icon size={14} strokeWidth={2.2} aria-hidden />
                      {describe.unit(item.score)}
                    </Score>
                  </Row>
                )
              )}
            </List>

            {hasYes24 && <Source>도서 정보 제공: 예스24</Source>}
          </>
        )}
      </Panel>
    </>
  );
}

/** 처음 불러올 때 자리를 잡아 두는 회색 블록 (레이아웃이 튀지 않도록) */
function Skeleton() {
  return (
    <div aria-hidden>
      <SkeletonCard />
      {[0, 1, 2, 3].map((i) => (
        <SkeletonRow key={i}>
          <SkeletonBlock $w="20px" $h="20px" />
          <SkeletonBlock $w="40px" $h="60px" />
          <div style={{ flex: 1 }}>
            <SkeletonBlock $w="60%" $h="14px" />
            <SkeletonBlock $w="40%" $h="12px" style={{ marginTop: 6 }} />
          </div>
        </SkeletonRow>
      ))}
    </div>
  );
}

/* ───────── 스타일 ───────── */

const fadeIn = keyframes`
  from { opacity: 0; transform: translateY(6px); }
  to   { opacity: 1; transform: translateY(0); }
`;

const shimmer = keyframes`
  0%   { opacity: 0.55; }
  50%  { opacity: 1; }
  100% { opacity: 0.55; }
`;

const reducedMotion = css`
  @media (prefers-reduced-motion: reduce) {
    animation: none;
  }
`;

const Controls = styled.div`
  padding: 0 ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(4)};
  background: ${({ theme }) => theme.colors.background};
`;

const CaptionRow = styled.div`
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: ${({ theme }) => theme.space(2)};
  min-height: 36px;
`;

const Caption = styled.p`
  font-size: ${({ theme }) => theme.fontSize.sm};
  color: ${({ theme }) => theme.colors.textSecondary};
  word-break: keep-all;
`;

const MonthStepper = styled.div`
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.pill};
`;

const StepButton = styled.button`
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  color: ${({ theme }) => theme.colors.textPrimary};

  &:disabled {
    color: ${({ theme }) => theme.colors.textTertiary};
    opacity: 0.5;
    cursor: default;
  }

  &:active:not(:disabled) {
    background: ${({ theme }) => theme.colors.surfaceMuted};
  }
`;

const MonthText = styled.span`
  min-width: 82px;
  text-align: center;
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 700;
  font-variant-numeric: tabular-nums;
`;

const Panel = styled.section`
  padding: 0 ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(10)};
  animation: ${fadeIn} 220ms cubic-bezier(0.2, 0, 0, 1);
  ${reducedMotion}
`;

/* 1위: 딥그린 배경의 하이라이트 카드 */
const ChampionCard = styled.article`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(5)};
  padding: ${({ theme }) => theme.space(5)};
  border-radius: ${({ theme }) => theme.radius.lg};
  color: ${({ theme }) => theme.colors.onAccent};
  background:
    radial-gradient(circle at 100% 0%, rgba(255, 255, 255, 0.12), transparent 50%),
    ${({ theme }) => theme.colors.accent};
`;

const ChampionCover = styled.div`
  flex-shrink: 0;
`;

const ChampionInfo = styled.div`
  display: flex;
  flex-direction: column;
  min-width: 0;
`;

const ChampionBadge = styled.span`
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 4px;
  padding: 4px 10px 4px 8px;
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: 12px;
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
  background: ${({ theme }) => theme.colors.onAccent};
`;

const ChampionTitle = styled.h2`
  margin-top: ${({ theme }) => theme.space(3)};
  font-size: ${({ theme }) => theme.fontSize.xl};
  font-weight: 800;
  letter-spacing: -0.04em;
  word-break: keep-all;
`;

const ChampionAuthor = styled.p`
  font-size: ${({ theme }) => theme.fontSize.sm};
  opacity: 0.75;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const ChampionScore = styled.p`
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: ${({ theme }) => theme.space(4)};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 600;
  word-break: keep-all;

  svg {
    flex-shrink: 0;
  }
`;

const Yes24Link = styled.a`
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 3px;
  margin-top: ${({ theme }) => theme.space(2)};
  font-size: 12px;
  font-weight: 600;
  opacity: 0.8;
  text-decoration: underline;
  text-underline-offset: 2px;
`;

const ChampionQuote = styled.blockquote`
  margin-top: ${({ theme }) => theme.space(3)};
  padding: ${({ theme }) => theme.space(4)};
  border: 1px solid ${({ theme }) => theme.colors.accent};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.accentSoft};
`;

const QuoteText = styled.p`
  font-family: ${({ theme }) => theme.font.serif};
  font-size: 16px;
  line-height: 1.7;
  letter-spacing: -0.02em;
  word-break: keep-all;
`;

const QuoteMeta = styled.p`
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: ${({ theme }) => theme.space(2)};
  font-size: 12.5px;
  color: ${({ theme }) => theme.colors.textSecondary};

  span {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    font-weight: 700;
    color: ${({ theme }) => theme.colors.accent};
  }
`;

const List = styled.ol``;

/* 선택된 책: 1위 카드와 같은 모양 그대로, 위아래로 살짝 띄워요 */
const SelectedItem = styled.li`
  margin: ${({ theme }) => theme.space(2)} 0;
  scroll-margin: ${({ theme }) => theme.space(4)};
  animation: ${fadeIn} 220ms cubic-bezier(0.2, 0, 0, 1);
  ${reducedMotion}

  &:first-child {
    margin-top: 0;
  }
`;

/* 나머지 순위: 누르면 크게 볼 수 있어요 */
const Row = styled.li`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(4)};
  padding: ${({ theme }) => `${theme.space(3)} ${theme.space(1)}`};
  border-radius: ${({ theme }) => theme.radius.sm};
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
  transition: background-color ${({ theme }) => theme.motion.fast};
  animation: ${fadeIn} 260ms cubic-bezier(0.2, 0, 0, 1) both;
  ${reducedMotion}

  & + & {
    border-top: 1px solid ${({ theme }) => theme.colors.border};
  }

  @media (hover: hover) {
    &:hover {
      background: ${({ theme }) => theme.colors.surfaceMuted};
    }
  }

  &:active {
    background: ${({ theme }) => theme.colors.surfaceMuted};
  }

  &:focus-visible {
    outline: 2px solid ${({ theme }) => theme.colors.accent};
    outline-offset: -2px;
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
`;

const RankNumber = styled.span`
  width: 22px;
  flex-shrink: 0;
  text-align: center;
  font-size: ${({ theme }) => theme.fontSize.lg};
  font-weight: 800;
  color: ${({ $top, theme }) => ($top ? theme.colors.accent : theme.colors.textTertiary)};
  font-variant-numeric: tabular-nums;
`;

const RowText = styled.div`
  flex: 1;
  min-width: 0;
`;

const RowTitle = styled.p`
  font-weight: 700;
  letter-spacing: -0.02em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const RowSub = styled.p`
  font-size: ${({ theme }) => theme.fontSize.sm};
  color: ${({ theme }) => theme.colors.textSecondary};
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const RowQuote = styled(RowSub)`
  font-family: ${({ theme }) => theme.font.serif};
`;

const Score = styled.span`
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  gap: 4px;
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
  font-variant-numeric: tabular-nums;
`;

const Source = styled.p`
  margin-top: ${({ theme }) => theme.space(4)};
  text-align: right;
  font-size: 11px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;

const SkeletonBlock = styled.div`
  width: ${({ $w }) => $w};
  height: ${({ $h }) => $h};
  border-radius: 6px;
  background: ${({ theme }) => theme.colors.surfaceMuted};
  animation: ${shimmer} 1.2s ease-in-out infinite;
  ${reducedMotion}
`;

const SkeletonCard = styled(SkeletonBlock).attrs({ $w: '100%', $h: '172px' })`
  border-radius: ${({ theme }) => theme.radius.lg};
`;

const SkeletonRow = styled.div`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(4)};
  padding: ${({ theme }) => `${theme.space(3)} ${theme.space(1)}`};
`;
