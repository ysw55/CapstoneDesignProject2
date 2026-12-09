/**
 * 책 완독 테마 그림 재료.
 * 서버(AI)는 색 · 이름표(enum)만 정하고, 실제 모양은 여기 정해 둔 SVG 경로로만 그린다.
 * (AI 가 만든 마크업을 화면에 넣지 않으므로 XSS 걱정이 없다)
 */

/** 장식 아이콘 — 24×24 기준 채움 경로 */
export const ORNAMENT_PATHS = {
  STAR: 'M12 2l2.9 6.3 6.9.7-5.2 4.6 1.5 6.8L12 17l-6.1 3.4 1.5-6.8L2.2 9l6.9-.7z',
  MOON: 'M20 14.5A8.5 8.5 0 1 1 9.5 4a6.8 6.8 0 0 0 10.5 10.5z',
  LEAF: 'M4 20C4 10 10 4 20 4c0 10-6 16-16 16z',
  HEART: 'M12 21s-8-5.2-8-11a4.5 4.5 0 0 1 8-2.8A4.5 4.5 0 0 1 20 10c0 5.8-8 11-8 11z',
  SPARKLE: 'M12 2c.6 5 2.4 7.4 10 10-7.6 2.6-9.4 5-10 10-.6-5-2.4-7.4-10-10 7.6-2.6 9.4-5 10-10z',
  DROP: 'M12 2s7 7.6 7 12.5a7 7 0 0 1-14 0C5 9.6 12 2 12 2z',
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
