import React from 'react';
import styled, { css } from 'styled-components';
import BookSpine, { spineWeight } from './BookSpine';
import ShelfOrnament from './ShelfOrnament';
import { formatDate } from '../../utils/format';

/**
 * 호두나무 책장 가구 — 내 책장(BookshelfPage)과 다른 사람 프로필의 책장(ReadOnlyBookcase)이 함께 써요.
 * 맨 위 상판(Crown) → 검은 프레임(Cabinet, 안에 CabinetDecor 장식) → 칸(Shelf) 마다 책 줄 + 선반(Plank) → 받침대(Plinth)
 */

export const SPINES_PER_SHELF = 10;

const PILLAR = '26px';

/** 프레임 장식: 상단 중앙 장식 · 양옆 덩굴 · 기둥 머리와 받침 */
export function CabinetDecor() {
  return (
    <>
      <Keystone aria-hidden />
      <ShelfOrnament side="left" />
      <ShelfOrnament side="right" />
      <PillarBlock $side="left" aria-hidden />
      <PillarBlock $side="right" aria-hidden />
      <PillarBlock $side="left" $bottom aria-hidden />
      <PillarBlock $side="right" $bottom aria-hidden />
    </>
  );
}

/**
 * 읽기 전용 책장 — 책등만 꽂혀 있고 편집 · 끌어 옮기기 버튼은 없어요. 책을 누르면 onSelect(book)
 * @param books 화면용 책 (mapShelfBook 결과), 이미 책장 순서대로
 */
export function ReadOnlyBookcase({ books, onSelect }) {
  const rows = Array.from({ length: Math.ceil(books.length / SPINES_PER_SHELF) }, (_, i) =>
    books.slice(i * SPINES_PER_SHELF, (i + 1) * SPINES_PER_SHELF)
  );
  return (
    <Shelves>
      <Crown aria-hidden />
      <Cabinet>
        <CabinetDecor />
        {rows.map((row) => (
          <Shelf key={row[0].id}>
            <SpineRow>
              {row.map((book) => (
                <SpineCell key={book.id} $weight={spineWeight(book.id)} $fill={row.length >= SPINES_PER_SHELF}>
                  <SpineButton
                    type="button"
                    aria-label={`${book.title} 정보 보기`}
                    title={`${book.title} · ${formatDate(book.completedAt)} 완독`}
                    onClick={() => onSelect?.(book)}
                  >
                    <BookSpine
                      title={book.title}
                      author={book.author}
                      color={book.coverColor}
                      paletteColors={book.paletteColors}
                      spineImageUrl={book.spineImageUrl}
                      seed={book.id}
                      certified={book.certified}
                    />
                  </SpineButton>
                </SpineCell>
              ))}
            </SpineRow>
            <Plank aria-hidden />
            <SpineFooter />
          </Shelf>
        ))}
      </Cabinet>
      <Plinth aria-hidden />
    </Shelves>
  );
}

const SpineRow = styled.div`
  display: flex;
  align-items: flex-end;
  gap: 2px;
  padding: 0 14px;
  container-type: inline-size; /* 책등 폭이 이 줄 너비를 기준으로 줄어든다 */
`;

/* 내 책장과 같은 비중으로 폭을 나눠요 (한 줄이 가득 차면 남는 공간 없이, 덜 찬 줄은 늘어나지 않게) */
const SpineCell = styled.div`
  position: relative;
  ${({ $weight, $fill }) => css`
    flex: ${$weight} 1 0;
    min-width: 0;
    ${!$fill && `max-width: calc(${$weight} * (100cqw - 46px) / 400);`}
  `}
`;

const SpineButton = styled.button`
  display: block;
  width: 100%;
  padding: 0;
  border-radius: 2px;
  transition: transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: translateY(-4px);
  }

  &:focus-visible {
    outline: 2px solid ${({ theme }) => theme.furniture.trim};
    outline-offset: 2px;
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;

    &:active {
      transform: none;
    }
  }
`;

const SpineFooter = styled.div`
  height: ${({ theme }) => theme.space(4)};
`;

export const Shelves = styled.div`
  padding: 0 ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(8)};
`;

/* 책장 맨 위 상판 + 몰딩 */
export const Crown = styled.div`
  position: relative;
  height: 24px;
  margin: 0 -6px;
  border-radius: 3px 3px 0 0;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.14), transparent 40%),
    linear-gradient(
      180deg,
      ${({ theme }) => theme.furniture.top} 0 40%,
      ${({ theme }) => theme.furniture.line} 40% 48%,
      ${({ theme }) => theme.furniture.frame} 48%
    );
  border-bottom: 2px solid ${({ theme }) => theme.furniture.line};
  box-shadow: 0 0 0 1px ${({ theme }) => theme.furniture.line};

  /* 몰딩의 이빨(덴틸) 무늬 */
  &::after {
    content: '';
    position: absolute;
    right: 6px;
    bottom: 2px;
    left: 6px;
    height: 5px;
    background: repeating-linear-gradient(
      90deg,
      ${({ theme }) => theme.furniture.groove} 0 5px,
      transparent 5px 9px
    );
  }
`;

/* 검은 프레임. 양옆 기둥에는 세로 홈(플루팅)을 판다 */
export const Cabinet = styled.div`
  position: relative;
  padding: 34px ${PILLAR} 0;
  background: ${({ theme }) => theme.furniture.frame};
  box-shadow: 0 0 0 1px ${({ theme }) => theme.furniture.line};

  &::before,
  &::after {
    content: '';
    position: absolute;
    top: 40px;
    bottom: 12px;
    width: ${PILLAR};
    border-block: 2px solid ${({ theme }) => theme.furniture.groove};
    background: linear-gradient(
      90deg,
      transparent 0 18%,
      ${({ theme }) => theme.furniture.groove} 18% 28%,
      transparent 28% 44%,
      ${({ theme }) => theme.furniture.groove} 44% 54%,
      transparent 54% 70%,
      ${({ theme }) => theme.furniture.groove} 70% 80%,
      transparent 80%
    );
    pointer-events: none;
  }

  &::before {
    left: 0;
  }

  &::after {
    right: 0;
  }
`;

/* 상단 중앙 장식 */
export const Keystone = styled.div`
  position: absolute;
  top: 6px;
  left: 50%;
  width: 22px;
  height: 18px;
  transform: translateX(-50%);
  border-radius: 3px;
  background: linear-gradient(
    180deg,
    ${({ theme }) => theme.furniture.trim},
    ${({ theme }) => theme.furniture.woodDark}
  );
  border: 1px solid ${({ theme }) => theme.furniture.line};
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.4);
`;

/* 기둥 머리(위)와 받침(아래) 블록 */
export const PillarBlock = styled.div`
  position: absolute;
  ${({ $bottom }) => ($bottom ? 'bottom: 0; height: 14px;' : 'top: 6px; height: 28px;')}
  ${({ $side }) => `${$side}: -4px;`}
  width: calc(${PILLAR} + 8px);
  border: 2px solid ${({ theme }) => theme.furniture.line};
  border-radius: 2px;
  background: linear-gradient(
    180deg,
    ${({ theme }) => theme.furniture.bevel},
    ${({ theme }) => theme.furniture.frame} 45%,
    ${({ theme }) => theme.furniture.groove}
  );
  box-shadow: 0 2px 3px rgba(0, 0, 0, 0.35);
  pointer-events: none;
`;

/* 받침대 */
export const Plinth = styled.div`
  height: 20px;
  margin: 0 -6px;
  border-top: 2px solid ${({ theme }) => theme.furniture.line};
  border-radius: 0 0 10px 10px;
  box-shadow: 0 0 0 1px ${({ theme }) => theme.furniture.line};
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.1), transparent 35%),
    ${({ theme }) => theme.furniture.frame};
  filter: drop-shadow(0 10px 10px rgba(17, 17, 17, 0.3));

  /* 꼬임 줄무늬 장식 */
  &::before {
    content: '';
    display: block;
    height: 8px;
    margin: 4px 14px 0;
    border-block: 1px solid ${({ theme }) => theme.furniture.groove};
    background: repeating-linear-gradient(
      135deg,
      ${({ theme }) => theme.furniture.groove} 0 2px,
      transparent 2px 6px
    );
  }
`;

/* 칸마다 원목 뒷판(세로 판자 결). 첫 칸의 윗부분은 아치 모양 */
export const Shelf = styled.section`
  padding-top: ${({ theme }) => theme.space(5)};
  border: solid ${({ theme }) => theme.furniture.line};
  border-width: 0 2px;
  /* 기둥 안쪽 모서리가 앞으로 튀어나온 느낌 */
  box-shadow:
    -2px 0 0 ${({ theme }) => theme.furniture.bevel},
    2px 0 0 ${({ theme }) => theme.furniture.bevel};
  background:
    /* 기둥 옆은 움푹 들어가 어둡게 */
    linear-gradient(90deg, rgba(0, 0, 0, 0.45), transparent 14%, transparent 86%, rgba(0, 0, 0, 0.45)),
    repeating-linear-gradient(
      90deg,
      transparent 0 46px,
      rgba(0, 0, 0, 0.22) 46px 47px,
      rgba(255, 255, 255, 0.04) 47px 48px
    ),
    linear-gradient(
      180deg,
      ${({ theme }) => theme.furniture.wood},
      ${({ theme }) => theme.furniture.woodDark}
    );

  &:first-of-type {
    padding-top: ${({ theme }) => theme.space(11)};
    border-top-width: 2px;
    border-radius: 50% 50% 0 0 / 52px 52px 0 0;
    box-shadow:
      -2px 0 0 ${({ theme }) => theme.furniture.bevel},
      2px 0 0 ${({ theme }) => theme.furniture.bevel},
      inset 0 14px 18px -10px rgba(0, 0, 0, 0.55);
  }
`;

/* 책이 올라앉은 오크 선반 */
export const Plank = styled.div`
  height: 16px;
  border-block: 2px solid ${({ theme }) => theme.furniture.line};
  background: linear-gradient(
    180deg,
    ${({ theme }) => theme.furniture.plank} 0 2px,
    ${({ theme }) => theme.furniture.plankEdge} 2px 4px, /* 윗선 아래로 반사광 */
    ${({ theme }) => theme.furniture.plank} 4px
  );
  box-shadow: 0 8px 12px -4px rgba(0, 0, 0, 0.55);
`;

/* 책장 고르기 칩 줄 (내 책장 · 다른 사람 책장 공용) */
export const ShelfTabs = styled.div`
  display: flex;
  gap: ${({ theme }) => theme.space(2)};
  margin: 0 0 ${({ theme }) => theme.space(4)};
  padding: 0 ${({ theme }) => theme.layout.gutter};
  overflow-x: auto;
  scrollbar-width: none;

  &::-webkit-scrollbar {
    display: none;
  }
`;

export const ShelfChip = styled.button`
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 14px;
  border: 1px solid ${({ $active, theme }) => ($active ? theme.colors.accent : theme.colors.border)};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 700;
  white-space: nowrap;
  color: ${({ $active, theme }) => ($active ? theme.colors.onAccent : theme.colors.textPrimary)};
  background: ${({ $active, theme }) => ($active ? theme.colors.accent : theme.colors.surface)};
  transition:
    background ${({ theme }) => theme.motion.fast},
    transform ${({ theme }) => theme.motion.fast};

  em {
    font-style: normal;
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    opacity: 0.7;
  }

  &:active {
    transform: scale(0.95);
  }
`;
