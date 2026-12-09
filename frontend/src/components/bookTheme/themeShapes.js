/**
 * 책 완독 테마 그림 재료.
 * 서버(AI)는 색 · 이름표(enum) · 표지에서 잘라 쓸 위치(숫자)만 정하고, 실제 모양은 여기 정해 둔 SVG 로만 그린다.
 * (AI 가 만든 마크업을 화면에 넣지 않으므로 XSS 걱정이 없다)
 */

/** 장식 아이콘 — 24×24 기준 채움 경로 (PLANET · FLOWER 는 OrnamentGlyph 가 따로 그림) */
export const ORNAMENT_PATHS = {
  STAR: 'M12 2l2.9 6.3 6.9.7-5.2 4.6 1.5 6.8L12 17l-6.1 3.4 1.5-6.8L2.2 9l6.9-.7z',
  MOON: 'M20 14.5A8.5 8.5 0 1 1 9.5 4a6.8 6.8 0 0 0 10.5 10.5z',
  LEAF: 'M4 20C4 10 10 4 20 4c0 10-6 16-16 16z',
  HEART: 'M12 21s-8-5.2-8-11a4.5 4.5 0 0 1 8-2.8A4.5 4.5 0 0 1 20 10c0 5.8-8 11-8 11z',
  SPARKLE: 'M12 2c.6 5 2.4 7.4 10 10-7.6 2.6-9.4 5-10 10-.6-5-2.4-7.4-10-10 7.6-2.6 9.4-5 10-10z',
  DROP: 'M12 2s7 7.6 7 12.5a7 7 0 0 1-14 0C5 9.6 12 2 12 2z',
  CLOUD: 'M6.5 19a4.5 4.5 0 0 1-.4-8.98A6 6 0 0 1 17.6 8.6 5 5 0 0 1 17.5 19z',
};

/** 같은 테마는 늘 같은 그림이 나오도록 하는 작은 난수기 (themeId 등을 씨앗으로) */
export function seededRandom(seed) {
  let s = (Math.abs(Math.floor(Number(seed) || 1)) % 2147483646) + 1;
  return () => {
    s = (s * 16807) % 2147483647;
    return (s - 1) / 2147483646;
  };
}

/** CSS 각도(0° = 위쪽, 시계 방향)를 SVG linearGradient 좌표로 */
export function gradientVector(angle = 160) {
  const rad = (angle * Math.PI) / 180;
  const dx = Math.sin(rad) / 2;
  const dy = -Math.cos(rad) / 2;
  return { x1: 0.5 - dx, y1: 0.5 - dy, x2: 0.5 + dx, y2: 0.5 + dy };
}

export function cssGradient(colors = [], angle = 160) {
  if (colors.length === 0) return 'transparent';
  if (colors.length === 1) return colors[0];
  return `linear-gradient(${angle}deg, ${colors.join(', ')})`;
}

const clamp = (v, min, max) => Math.min(max, Math.max(min, v));

/**
 * 표지에서 crop({ x, y, width }: 표지 크기에 대한 비율)을 boxW × boxH 상자에 꽉 차게 놓을 때의 그림 위치 · 크기.
 * 상자 비율이 crop 과 달라도 빈 곳이 생기지 않게 크기를 키우고 가장자리를 넘지 않게 맞춘다.
 */
export function coverPlacement(crop, coverAspect, boxW, boxH) {
  let w = boxW / clamp(crop.width, 0.2, 1);
  if (w * coverAspect < boxH) w = boxH / coverAspect; // 세로가 모자라면 더 키움
  if (w < boxW) w = boxW;
  const h = w * coverAspect;
  const x = clamp(boxW / 2 - crop.x * w, boxW - w, 0);
  const y = clamp(boxH / 2 - crop.y * h, boxH - h, 0);
  return { x, y, w, h };
}

/** 배너 · 테두리에 쓸 그림: AI 배너 그림 > 표지 잘라 쓰기 > 없음(그라데이션) */
export function themeArt(theme) {
  if (theme?.bannerImageUrl) return { kind: 'image', url: theme.bannerImageUrl };
  if (theme?.coverImageUrl && theme?.spec?.art) return { kind: 'cover', url: theme.coverImageUrl, art: theme.spec.art };
  return null;
}

export const TITLE_FONTS = {
  SERIF: `'Noto Serif KR', 'Nanum Myeongjo', serif`,
  SANS: `'Pretendard Variable', Pretendard, -apple-system, 'Apple SD Gothic Neo', 'Noto Sans KR', sans-serif`,
};
