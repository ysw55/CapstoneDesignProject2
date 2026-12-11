/**
 * 프론트에 고정으로 두는 데이터.
 * - 커뮤니티 피드 / 내 책장 / 사용자는 백엔드 DB 에서 불러온다 (서버 시작 시 시연용 샘플이 자동 입력됨)
 * - 랭킹은 서버 집계 API(/api/rankings/books)를 사용한다
 * 인용문은 국내 번역본마다 표현이 조금씩 다를 수 있다.
 */

/* ───────── 상황 태그 ─────────
 * 서버 tag.name 과 label 이 같아야 한다 (백엔드 DefaultTagInitializer 와 동일한 목록) */
export const TAG_OPTIONS = [
  { emoji: '💧', label: '위로가 필요할 때' },
  { emoji: '🌱', label: '새로운 시작 앞에서' },
  { emoji: '🌙', label: '마음이 조급할 때' },
  { emoji: '🔥', label: '다시 일어서고 싶을 때' },
  { emoji: '✨', label: '꿈을 응원받고 싶을 때' },
  { emoji: '☕', label: '여유가 필요할 때' },
  { emoji: '💌', label: '사랑이 어려울 때' },
];

/** 서버 태그 이름 → { emoji, label } (목록에 없으면 기본 이모지) */
export const tagFromName = (name) => TAG_OPTIONS.find((t) => t.label === name) ?? { emoji: '🏷️', label: name };

/* 새로 꽂히는 책에 순서대로 돌아가며 입히는 표지 색 (딥그린 + 무채색) */
export const COVER_PALETTE = ['#1B4D3E', '#212529', '#E9ECEF', '#2F6B57', '#495057', '#ADB5BD'];
