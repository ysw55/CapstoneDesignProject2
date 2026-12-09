import React from 'react';
import styled from 'styled-components';
import { isLightColor } from '../../utils/format';
import { ORNAMENT_PATHS } from '../bookTheme/themeShapes';

/**
 * 닉네임 첫 글자 아바타. 완독 보상으로 받은 스킨(배경색/테두리색)이 있으면 그 색으로 칠한다.
 * bookTheme(책 완독 테마)이 있으면 테두리 장식 대신 테마 링 + 장식 아이콘을 두른다 (서버가 둘 중 하나만 허용).
 */
export default function ProfileAvatar({ name = '', background, border, image, frame, bookTheme, size = 44 }) {
  const initial = name.trim().charAt(0).toUpperCase() || '?';
  const themeBorder = !frame && bookTheme?.spec ? bookTheme.spec.border : null;
  const circle = (
    <Circle
      aria-hidden
      $size={size}
      $bg={background}
      $border={border}
      $frame={frame}
      $themeBorder={themeBorder}
      $light={background ? isLightColor(background) : false}
    >
      {image ? <Photo src={image} alt="" /> : initial}
    </Circle>
  );
  if (themeBorder) {
    const ornament = ORNAMENT_PATHS[themeBorder.ornament];
    const glyph = Math.max(12, Math.round(size * 0.3));
    return (
      <ThemeRingWrap aria-hidden $size={size} $ring={themeRing(themeBorder)}>
        {circle}
        {ornament && (
          <Ornament viewBox="0 0 24 24" width={glyph} height={glyph} $size={size} focusable="false">
            <path d={ornament} fill={themeBorder.ornamentColor ?? themeBorder.colors[0]} strokeWidth={2.5} strokeLinejoin="round" />
          </Ornament>
        )}
      </ThemeRingWrap>
    );
  }
  // 그라데이션 링은 box-shadow 로 못 그리므로 바깥에 링 레이어를 두른다
  return RING_LAYERS[frame] ? (
    <RingWrap aria-hidden $size={size} $layer={RING_LAYERS[frame]}>
      {circle}
    </RingWrap>
  ) : (
    circle
  );
}

/* 상점에서 산 테두리 장식 — 색 테두리 대신 적용 */
const FRAMES = {
  DEMIAN: (theme) => `0 0 0 2px ${theme.colors.surface}`, // 바깥 링은 RingWrap 이 그림
  GOLD_RING: (theme) => `0 0 0 2px ${theme.colors.surface}, 0 0 0 5px #D4A017`,
};

/**
 * 『데미안』 — 싱클레어가 오가던 밝음과 어둠의 "두 세계"를 반으로 나뉜 금빛/남색 링으로,
 * 링 위쪽의 작은 금빛 점은 알을 깨고 나오는 새(아브락사스)를 닮은 빛을 나타낸다.
 */
const RING_LAYERS = {
  DEMIAN: {
    ring: 'conic-gradient(from 90deg, #E8C766 0 50%, #2B2D5B 50% 100%)',
    dot: '#E8C766',
    dotBorder: '#2B2D5B',
  },
};

/** 'BORDER_RRGGBB' = 단색 링, 그 밖은 FRAMES 의 장식. 알 수 없는 코드는 null */
function frameShadow(frame, theme) {
  if (!frame) return null;
  if (FRAMES[frame]) return FRAMES[frame](theme);
  const m = /^BORDER_([0-9A-Fa-f]{6})$/.exec(frame);
  return m ? `0 0 0 3px #${m[1]}` : null;
}

/** 책 완독 테마 링: SOLID 단색, GRADIENT 색이 한 바퀴 도는 링, DOUBLE 은 box-shadow 두 줄(themeShadow) */
function themeRing(border) {
  const colors = border.colors?.length ? border.colors : ['#888888'];
  if (border.style === 'DOUBLE') return null;
  if (border.style === 'GRADIENT' && colors.length > 1) {
    return `conic-gradient(from 200deg, ${[...colors, colors[0]].join(', ')})`;
  }
  return colors[0];
}

function themeShadow(border, theme) {
  if (border.style !== 'DOUBLE') return `0 0 0 2px ${theme.colors.surface}`;
  const outer = border.colors[0];
  const inner = border.colors[1] ?? outer;
  return `0 0 0 2px ${theme.colors.surface}, 0 0 0 4px ${inner}, 0 0 0 6px ${theme.colors.surface}, 0 0 0 8px ${outer}`;
}

const Photo = styled.img`
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
`;

const Circle = styled.span`
  position: relative; /* 링 레이어(RingWrap ::before)보다 위에 그려지도록 */
  z-index: 1;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  overflow: hidden;
  width: ${({ $size }) => $size}px;
  height: ${({ $size }) => $size}px;
  border-radius: 50%;
  font-size: ${({ $size }) => Math.round($size * 0.4)}px;
  font-weight: 800;
  color: ${({ $bg, $light, theme }) => ($bg ? ($light ? '#212529' : '#FFFFFF') : theme.colors.accent)};
  background: ${({ $bg, theme }) => $bg ?? theme.colors.accentSoft};
  box-shadow: ${({ $frame, $border, $themeBorder, theme }) =>
    ($themeBorder ? themeShadow($themeBorder, theme) : null) ??
    frameShadow($frame, theme) ??
    ($border ? `0 0 0 3px ${$border}` : 'none')};
  transition:
    background ${({ theme }) => theme.motion.normal},
    box-shadow ${({ theme }) => theme.motion.normal};
`;

const RingWrap = styled.span`
  position: relative;
  display: inline-grid;
  flex-shrink: 0;

  &::before {
    content: '';
    position: absolute;
    inset: -5px;
    border-radius: 50%;
    background: ${({ $layer }) => $layer.ring};
    z-index: 0;
  }

  &::after {
    content: '';
    position: absolute;
    top: -5px;
    left: 50%;
    width: ${({ $size }) => Math.max(6, Math.round($size * 0.14))}px;
    height: ${({ $size }) => Math.max(6, Math.round($size * 0.14))}px;
    transform: translate(-50%, -30%);
    border: 1.5px solid ${({ $layer }) => $layer.dotBorder};
    border-radius: 50%;
    background: ${({ $layer }) => $layer.dot};
    z-index: 2;
  }
`;

/* 책 완독 테마 링 (ring 이 null 이면 DOUBLE: Circle 의 box-shadow 가 그린다) */
const ThemeRingWrap = styled.span`
  position: relative;
  display: inline-grid;
  flex-shrink: 0;

  &::before {
    content: '';
    position: absolute;
    inset: -5px;
    border-radius: 50%;
    background: ${({ $ring }) => $ring ?? 'transparent'};
    z-index: 0;
  }
`;

/* 장식 아이콘은 오른쪽 위에, 카드 바탕색 테두리를 둘러 어떤 배경에서도 보이게 */
const Ornament = styled.svg`
  position: absolute;
  top: ${({ $size }) => -Math.round($size * 0.06) - 4}px;
  right: ${({ $size }) => -Math.round($size * 0.06) - 4}px;
  z-index: 2;
  overflow: visible;

  path {
    stroke: ${({ theme }) => theme.colors.surface};
    paint-order: stroke;
  }
`;
