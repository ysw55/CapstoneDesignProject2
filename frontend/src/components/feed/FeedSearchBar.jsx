import React, { useEffect, useRef } from 'react';
import styled, { keyframes } from 'styled-components';
import { Search, X } from 'lucide-react';
import { SEARCH_TYPES } from '../../api/quotes';

/** 검색 기준 칩 — 순서대로 보여 줘요 */
export const SEARCH_OPTIONS = [
  { value: SEARCH_TYPES.BOOK_TITLE, label: '책 제목', placeholder: '책 제목으로 문장 검색...' },
  { value: SEARCH_TYPES.USER, label: '유저', placeholder: '작성자 닉네임으로 검색...' },
  { value: SEARCH_TYPES.AUTHOR, label: '저자', placeholder: '저자 이름으로 검색...' },
];

export const searchLabelOf = (type) => SEARCH_OPTIONS.find((o) => o.value === type)?.label ?? '';

/**
 * 커뮤니티 상단 검색 영역 — 기준 칩(책 제목 · 유저 · 저자) + 검색어 입력.
 * 열리면 입력창에 바로 포커스가 가요. Enter 를 누르면 바로 찾고, 입력을 멈춰도 잠시 뒤 찾아요(부모가 처리).
 */
export default function FeedSearchBar({ id, searchType, onSearchTypeChange, query, onQueryChange, onSubmit, onClose }) {
  const inputRef = useRef(null);
  const placeholder = SEARCH_OPTIONS.find((o) => o.value === searchType)?.placeholder;

  useEffect(() => {
    inputRef.current?.focus();
  }, []);

  const clear = () => {
    onQueryChange('');
    inputRef.current?.focus();
  };

  return (
    <Panel id={id} role="search" aria-label="커뮤니티 검색">
      <Segments role="radiogroup" aria-label="검색 기준">
        {SEARCH_OPTIONS.map((o) => (
          <Segment
            key={o.value}
            type="button"
            role="radio"
            aria-checked={searchType === o.value}
            $active={searchType === o.value}
            onClick={() => {
              onSearchTypeChange(o.value);
              inputRef.current?.focus();
            }}
          >
            {o.label}
          </Segment>
        ))}
      </Segments>

      <Form
        onSubmit={(e) => {
          e.preventDefault();
          onSubmit();
          inputRef.current?.blur(); // 휴대폰 키보드를 내려서 결과가 잘 보이게 해요
        }}
      >
        <Field>
          <Search size={18} strokeWidth={2} aria-hidden />
          <Input
            ref={inputRef}
            type="search"
            enterKeyHint="search"
            autoComplete="off"
            aria-label={placeholder}
            placeholder={placeholder}
            value={query}
            maxLength={100}
            onChange={(e) => onQueryChange(e.target.value)}
            onKeyDown={(e) => e.key === 'Escape' && onClose()}
          />
          {query && (
            <ClearButton type="button" aria-label="검색어 지우기" onClick={clear}>
              <X size={14} strokeWidth={2.6} />
            </ClearButton>
          )}
        </Field>
        <CloseButton type="button" onClick={onClose}>
          닫기
        </CloseButton>
      </Form>
    </Panel>
  );
}

const slideDown = keyframes`
  from { opacity: 0; transform: translateY(-6px); }
  to   { opacity: 1; transform: translateY(0); }
`;

const Panel = styled.div`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};
  padding: ${({ theme }) => `0 ${theme.layout.gutter} ${theme.space(4)}`};
  animation: ${slideDown} 220ms cubic-bezier(0.2, 0, 0, 1);

  @media (prefers-reduced-motion: reduce) {
    animation: none;
  }
`;

const Segments = styled.div`
  display: flex;
  padding: 3px;
  border-radius: ${({ theme }) => theme.radius.md};
  background: ${({ theme }) => theme.colors.surfaceMuted};
`;

const Segment = styled.button`
  flex: 1;
  min-width: 0;
  height: 32px;
  border-radius: ${({ theme }) => theme.radius.sm};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: ${({ $active }) => ($active ? 700 : 500)};
  white-space: nowrap;
  color: ${({ $active, theme }) => ($active ? theme.colors.textPrimary : theme.colors.textTertiary)};
  background: ${({ $active, theme }) => ($active ? theme.colors.surface : 'transparent')};
  box-shadow: ${({ $active, theme }) => ($active ? theme.shadow.card : 'none')};
  transition:
    background ${({ theme }) => theme.motion.fast},
    color ${({ theme }) => theme.motion.fast};

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
`;

const Form = styled.form`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
`;

const Field = styled.label`
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
  height: 44px;
  padding: 0 ${({ theme }) => theme.space(2)} 0 ${({ theme }) => theme.space(3)};
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.md};
  color: ${({ theme }) => theme.colors.textTertiary};
  background: ${({ theme }) => theme.colors.surface};
  transition: border-color ${({ theme }) => theme.motion.fast};

  &:focus-within {
    border-color: ${({ theme }) => theme.colors.accent};
  }

  svg {
    flex-shrink: 0;
  }
`;

const Input = styled.input`
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: none;
  font-size: ${({ theme }) => theme.fontSize.md};
  color: ${({ theme }) => theme.colors.textPrimary};
  background: transparent;

  &::placeholder {
    color: ${({ theme }) => theme.colors.textTertiary};
  }

  /* 브라우저 기본 지우기 버튼은 숨기고 직접 만든 버튼을 써요 */
  &::-webkit-search-cancel-button {
    display: none;
  }
`;

const ClearButton = styled.button`
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  color: ${({ theme }) => theme.colors.surface};
  background: ${({ theme }) => theme.colors.textTertiary};
`;

const CloseButton = styled.button`
  flex-shrink: 0;
  height: 44px;
  padding: 0 ${({ theme }) => theme.space(1)};
  font-size: ${({ theme }) => theme.fontSize.md};
  font-weight: 600;
  color: ${({ theme }) => theme.colors.textSecondary};
`;
