import React from 'react';
import { ORNAMENT_PATHS } from './themeShapes';

/** 아바타 테두리에 붙는 작은 장식 하나 (24×24 viewBox) */
export default function OrnamentGlyph({ name, color, size = 16, style, className }) {
  const shape = renderShape(name, color);
  if (!shape) return null;
  return (
    <svg viewBox="0 0 24 24" width={size} height={size} style={style} className={className} aria-hidden focusable="false">
      {shape}
    </svg>
  );
}

function renderShape(name, color) {
  switch (name) {
    case 'PLANET':
      return (
        <>
          <circle cx="12" cy="12" r="6.2" fill={color} />
          <ellipse cx="12" cy="12" rx="11" ry="3.4" fill="none" stroke={color} strokeWidth="1.6" transform="rotate(-22 12 12)" />
          <circle cx="10" cy="10" r="2" fill="#FFFFFF" opacity="0.35" />
        </>
      );
    case 'FLOWER':
      return (
        <g fill={color}>
          {[0, 72, 144, 216, 288].map((a) => (
            <ellipse key={a} cx="12" cy="6.6" rx="3.6" ry="5" transform={`rotate(${a} 12 12)`} />
          ))}
          <circle cx="12" cy="12" r="3" fill="#FFFFFF" opacity="0.75" />
        </g>
      );
    default:
      return ORNAMENT_PATHS[name] ? <path d={ORNAMENT_PATHS[name]} fill={color} /> : null;
  }
}
