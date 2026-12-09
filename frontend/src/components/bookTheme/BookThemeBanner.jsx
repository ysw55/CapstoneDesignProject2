import React, { useId, useMemo } from 'react';
import styled from 'styled-components';
import { ORNAMENT_PATHS, gradientVector, seededRandom } from './themeShapes';

const W = 360;
const H = 120;

/**
 * 책 완독 테마 배너 — 그라데이션 배경 위에 모티프(별 · 파도 · 꽃잎 …)를 그린다.
 * theme: 서버의 BookThemeDto ({ themeId, themeName, spec, ... })
 * children 은 배너 위에 올라가는 글자 (spec.textColor 로 칠해진다)
 */
export default function BookThemeBanner({ theme, height = 96, rounded = true, children, className }) {
  const gradientId = useId().replace(/:/g, '');
  const spec = theme?.spec;
  const motif = useMemo(() => (spec ? renderMotif(spec.motif, theme.themeId) : null), [spec, theme?.themeId]);
  if (!spec) return null;

  const colors = spec.background.colors;
  const v = gradientVector(spec.background.angle);

  return (
    <Wrap className={className} $height={height} $rounded={rounded} $text={spec.textColor}>
      <svg viewBox={`0 0 ${W} ${H}`} preserveAspectRatio="xMidYMid slice" aria-hidden focusable="false">
        <defs>
          <linearGradient id={gradientId} x1={v.x1} y1={v.y1} x2={v.x2} y2={v.y2}>
            {colors.map((c, i) => (
              <stop key={i} offset={colors.length === 1 ? 0 : i / (colors.length - 1)} stopColor={c} />
            ))}
          </linearGradient>
        </defs>
        <rect width={W} height={H} fill={`url(#${gradientId})`} />
        <g fill={spec.motif.color} stroke={spec.motif.color} opacity={spec.motif.opacity}>
          {motif}
        </g>
      </svg>
      {children && <Overlay>{children}</Overlay>}
    </Wrap>
  );
}

/** 모티프 종류별 그림. 위치는 themeId 를 씨앗으로 정해 매번 같다 */
function renderMotif(motif, seed) {
  const rnd = seededRandom(seed);
  const between = (a, b) => a + rnd() * (b - a);
  const many = (n, fn) => Array.from({ length: n }, (_, i) => fn(i));

  switch (motif?.type) {
    case 'STARS':
      return (
        <>
          {many(22, (i) => (
            <circle key={i} cx={between(0, W)} cy={between(0, H)} r={between(0.7, 1.9)} stroke="none" />
          ))}
          {many(4, (i) => (
            <Glyph key={`s${i}`} name="SPARKLE" x={between(20, W - 20)} y={between(10, H - 20)} size={between(8, 14)} />
          ))}
        </>
      );
    case 'MOON':
      return (
        <>
          <Glyph name="MOON" x={W - 78} y={14} size={46} />
          {many(12, (i) => (
            <circle key={i} cx={between(0, W - 100)} cy={between(0, H)} r={between(0.7, 1.6)} stroke="none" />
          ))}
        </>
      );
    case 'CLOUDS':
      return many(4, (i) => {
        const x = between(-20, W - 60);
        const y = between(10, H - 40);
        const s = between(0.7, 1.3);
        return (
          <g key={i} transform={`translate(${x} ${y}) scale(${s})`} stroke="none">
            <ellipse cx="30" cy="22" rx="30" ry="12" />
            <circle cx="22" cy="15" r="12" />
            <circle cx="40" cy="12" r="15" />
          </g>
        );
      });
    case 'WAVES':
      return many(3, (i) => {
        const y = 62 + i * 20;
        const amp = 8 - i * 1.5;
        const shift = between(0, 60);
        let d = `M${-shift} ${y}`;
        for (let x = -shift; x < W + 60; x += 60) d += ` q15 ${-amp} 30 0 t30 0`;
        return <path key={i} d={d} fill="none" strokeWidth={2.4} strokeLinecap="round" />;
      });
    case 'MOUNTAINS':
      return (
        <g stroke="none">
          <path d={`M0 ${H} L0 78 L60 44 L110 70 L170 30 L240 72 L290 48 L${W} 76 L${W} ${H} Z`} opacity={0.55} />
          <path d={`M0 ${H} L0 96 L70 66 L130 90 L200 58 L270 92 L320 74 L${W} 92 L${W} ${H} Z`} />
        </g>
      );
    case 'LEAVES':
      return many(9, (i) => (
        <Glyph key={i} name="LEAF" x={between(0, W - 20)} y={between(0, H - 20)} size={between(12, 22)} rotate={between(0, 360)} />
      ));
    case 'PETALS':
      return many(14, (i) => (
        <ellipse
          key={i}
          cx={0}
          cy={0}
          rx={between(4, 7)}
          ry={between(2, 3.5)}
          stroke="none"
          transform={`translate(${between(0, W)} ${between(0, H)}) rotate(${between(0, 180)})`}
        />
      ));
    case 'BUBBLES':
      return many(12, (i) => (
        <circle key={i} cx={between(0, W)} cy={between(0, H)} r={between(3, 12)} fill="none" strokeWidth={1.6} />
      ));
    case 'SNOW':
      return many(30, (i) => (
        <circle key={i} cx={between(0, W)} cy={between(0, H)} r={between(1, 2.6)} stroke="none" />
      ));
    case 'SUN':
      return (
        <g transform={`translate(${W - 56} 36)`} strokeWidth={2.4} strokeLinecap="round">
          <circle r="16" stroke="none" />
          {many(10, (i) => {
            const a = (i * Math.PI) / 5;
            return <line key={i} x1={Math.cos(a) * 24} y1={Math.sin(a) * 24} x2={Math.cos(a) * 32} y2={Math.sin(a) * 32} />;
          })}
        </g>
      );
    default:
      return null;
  }
}

function Glyph({ name, x, y, size, rotate = 0 }) {
  const s = size / 24;
  return (
    <path
      d={ORNAMENT_PATHS[name]}
      stroke="none"
      transform={`translate(${x} ${y}) rotate(${rotate} ${size / 2} ${size / 2}) scale(${s})`}
    />
  );
}

const Wrap = styled.div`
  position: relative;
  width: 100%;
  height: ${({ $height }) => $height}px;
  overflow: hidden;
  border-radius: ${({ $rounded, theme }) => ($rounded ? theme.radius.md : 0)};
  color: ${({ $text }) => $text};

  > svg {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
  }
`;

const Overlay = styled.div`
  position: relative;
  height: 100%;
`;
