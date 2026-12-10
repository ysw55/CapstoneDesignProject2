import React from 'react';
import styled from 'styled-components';
import { isLightColor } from '../../utils/format';
import OrnamentGlyph from '../bookTheme/OrnamentGlyph';
import { coverPlacement, cssGradient, themeArt } from '../bookTheme/themeShapes';

/**
 * 닉네임 첫 글자 아바타. 완독 보상으로 받은 스킨(배경색/테두리색)이 있으면 그 색으로 칠한다.
 * bookTheme(책 완독 테마)이 있으면 테두리 장식 대신 책 표지 그림으로 감싼 링 + 둘레 장식을 두르고,
 * 사진이 없으면 아바타 안쪽(프로필 배경)도 표지 그림(없으면 표지 색 그라데이션)으로 채운다 — 고른 배경색보다 우선.
 * 테마를 쓸 때는 표지 그림이 온전히 보이도록 닉네임 첫 글자를 그리지 않는다.
 */
export default function ProfileAvatar({ name = '', background, border, image, frame, bookTheme, size = 44 }) {
  const initial = name.trim().charAt(0).toUpperCase() || '?';
  const art = !frame && bookTheme?.spec ? themeArt(bookTheme) : null;
  const rawBorder = !frame && bookTheme?.spec ? bookTheme.spec.border : null;
  // 표지 그림 링이면 Circle 은 바탕색 2px 만 두르고 그림이 링을 채운다
  const themeBorder = rawBorder && art ? { ...rawBorder, style: 'ART' } : rawBorder;
  const themeFill = rawBorder && !image ? themeInnerFill(bookTheme.spec, art, size) : null;
  const circle = (
    <Circle
      aria-hidden
      $size={size}
      $bg={background}
      $fill={themeFill}
      $border={border}
      $frame={frame}
      $themeBorder={themeBorder}
      $light={background ? isLightColor(background) : false}
    >
      {image ? <Photo src={image} alt="" /> : themeBorder ? null : initial}
    </Circle>
  );
  if (themeBorder) {
    const band = ringBand(size);
    const outer = size + band * 2;
    const spec = bookTheme.spec;
    return (
      <ThemeRingWrap aria-hidden $band={band} $ring={art ? artRing(art, outer) : themeRing(themeBorder)} $edge={themeBorder.colors[0]}>
        {circle}
        {ornamentSpots(size, outer, themeBorder.ornament).map((o, i) => (
          <OrnamentGlyph
            key={i}
            name={themeBorder.ornament}
            size={o.size}
            color={[themeBorder.ornamentColor, spec.accentColor, spec.background.colors[0]][i] ?? themeBorder.ornamentColor}
            style={{ position: 'absolute', left: o.left, top: o.top, zIndex: 2 }}
            className="ornament"
          />
        ))}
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

/**
 * 테마 아바타 안쪽: 표지에서 테두리와 같은 부분을 더 가까이(2배) 확대해 채우고 살짝 어둡게 한다.
 * 표지가 없으면 표지 색 그라데이션. 글자색은 서버가 배경 밝기로 정한 textColor.
 */
function themeInnerFill(spec, art, size) {
  const shade = 'linear-gradient(rgba(0, 0, 0, 0.16), rgba(0, 0, 0, 0.16))';
  if (art?.kind === 'image') {
    return { background: `${shade}, center / cover no-repeat url("${art.url}")`, color: '#FFFFFF' };
  }
  if (art?.kind === 'cover') {
    const ring = art.art.ring;
    const p = coverPlacement({ ...ring, width: Math.max(0.2, ring.width / 2) }, art.art.coverAspect, size, size);
    return { background: `${shade}, ${p.x}px ${p.y}px / ${p.w}px ${p.h}px no-repeat url("${art.url}")`, color: '#FFFFFF' };
  }
  return { background: cssGradient(spec.background.colors, spec.background.angle), color: spec.textColor };
}

/** 테마 링 두께 — 표지 그림이 보이도록 아바타 크기의 약 1/10 */
function ringBand(size) {
  return Math.max(4, Math.round(size * 0.1));
}

/** 표지(또는 AI 배너 그림)에서 AI 가 고른 부분을 링 크기에 맞춰 깐다 */
function artRing(art, outer) {
  if (art.kind === 'image') return `center / cover no-repeat url("${art.url}")`;
  const p = coverPlacement(art.art.ring, art.art.coverAspect, outer, outer);
  return `${p.x}px ${p.y}px / ${p.w}px ${p.h}px no-repeat url("${art.url}")`;
}

/** 링 둘레의 장식 자리: 큰 것 하나(오른쪽 위) + 작은 것 둘. 작은 아바타는 하나만 */
function ornamentSpots(size, outer, name) {
  if (!name || name === 'NONE') return [];
  const spots = size >= 56 ? [[40, 0.3], [235, 0.2], [305, 0.14]] : [[40, 0.34]];
  const r = outer / 2;
  return spots.map(([deg, scale]) => {
    const g = Math.max(10, Math.round(size * scale));
    const a = (deg * Math.PI) / 180;
    return { size: g, left: r + r * Math.sin(a) - g / 2 - (outer - size) / 2, top: r - r * Math.cos(a) - g / 2 - (outer - size) / 2 };
  });
}

/** 책 완독 테마 링(표지 없을 때): SOLID 단색, GRADIENT 색이 한 바퀴 도는 링, DOUBLE 은 box-shadow 두 줄(themeShadow) */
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
  color: ${({ $fill, $bg, $light, theme }) => $fill?.color ?? ($bg ? ($light ? '#212529' : '#FFFFFF') : theme.colors.accent)};
  background: ${({ $fill, $bg, theme }) => $fill?.background ?? $bg ?? theme.colors.accentSoft};
  text-shadow: ${({ $fill }) => ($fill?.color === '#FFFFFF' ? '0 1px 4px rgba(0, 0, 0, 0.45)' : 'none')};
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
    inset: -${({ $band }) => $band}px;
    border-radius: 50%;
    background: ${({ $ring }) => $ring ?? 'transparent'};
    /* 표지 그림이 흰 바탕이어도 링 경계가 보이도록 테마 테두리 색으로 바깥선 */
    box-shadow: 0 0 0 2px ${({ $edge }) => $edge}, 0 2px 8px rgba(0, 0, 0, 0.18);
    z-index: 0;
  }

  /* 장식은 카드 바탕색 그림자를 둘러 어떤 그림 위에서도 보이게 */
  .ornament {
    overflow: visible;
    filter: drop-shadow(0 0 1.2px ${({ theme }) => theme.colors.surface}) drop-shadow(0 1px 1.5px rgba(0, 0, 0, 0.25));
  }
`;
