import React, { useEffect, useId, useRef, useState } from 'react';
import styled, { keyframes } from 'styled-components';
import { Check, ChevronDown } from 'lucide-react';

/**
 * 기본 <select> 대신 쓰는 드롭다운 (버튼 + 펼쳐지는 목록)
 *
 * <Dropdown
 *   label="랭킹 기준"                 // 화면 읽기 프로그램용 이름
 *   value="all"
 *   onChange={(value) => …}
 *   options={[{ value: 'all', label: '전체 랭킹', description: '…', icon: Users }, …]}
 *   align="right"                      // 목록을 버튼 오른쪽에 맞춤 (기본)
 * />
 *
 * 키보드: ↑↓ 이동, Home/End, Enter·Space 선택, Esc 닫기 / 바깥을 누르면 닫힘
 */
export default function Dropdown({ label, value, options, onChange, align = 'right' }) {
  const [open, setOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(0);
  const rootRef = useRef(null);
  const buttonRef = useRef(null);
  const optionRefs = useRef([]);
  const listId = useId();

  const selectedIndex = Math.max(0, options.findIndex((o) => o.value === value));
  const selected = options[selectedIndex];

  const openMenu = (index = selectedIndex) => {
    setActiveIndex(index);
    setOpen(true);
  };
  const close = (returnFocus = true) => {
    setOpen(false);
    if (returnFocus) buttonRef.current?.focus();
  };
  const choose = (index) => {
    const option = options[index];
    close();
    if (option && option.value !== value) onChange(option.value);
  };

  // 열려 있을 때 바깥을 누르면 닫기
  useEffect(() => {
    if (!open) return undefined;
    const onPointerDown = (e) => {
      if (!rootRef.current?.contains(e.target)) close(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    return () => document.removeEventListener('pointerdown', onPointerDown);
  }, [open]);

  // 키보드로 고르는 항목에 포커스를 옮겨 화면 읽기 프로그램이 읽게 함
  useEffect(() => {
    if (open) optionRefs.current[activeIndex]?.focus({ preventScroll: true });
  }, [open, activeIndex]);

  const onButtonKeyDown = (e) => {
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      openMenu(selectedIndex);
    }
  };

  const onListKeyDown = (e) => {
    const last = options.length - 1;
    const moves = {
      ArrowDown: () => setActiveIndex((i) => (i >= last ? 0 : i + 1)),
      ArrowUp: () => setActiveIndex((i) => (i <= 0 ? last : i - 1)),
      Home: () => setActiveIndex(0),
      End: () => setActiveIndex(last),
      Enter: () => choose(activeIndex),
      ' ': () => choose(activeIndex),
      Escape: () => close(),
      Tab: () => close(false),
    };
    if (moves[e.key]) {
      if (e.key !== 'Tab') e.preventDefault();
      moves[e.key]();
    }
  };

  return (
    <Root ref={rootRef}>
      <Trigger
        ref={buttonRef}
        type="button"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={listId}
        aria-label={`${label}: ${selected.label}`}
        $open={open}
        onClick={() => (open ? close() : openMenu())}
        onKeyDown={onButtonKeyDown}
      >
        {selected.icon && <selected.icon size={15} strokeWidth={2.2} aria-hidden />}
        <span>{selected.shortLabel ?? selected.label}</span>
        <Chevron size={16} strokeWidth={2.4} aria-hidden $open={open} />
      </Trigger>

      {open && (
        <Menu id={listId} role="listbox" aria-label={label} $align={align} onKeyDown={onListKeyDown}>
          {options.map((option, index) => {
            const isSelected = index === selectedIndex;
            return (
              <Option
                key={option.value}
                ref={(el) => (optionRefs.current[index] = el)}
                role="option"
                aria-selected={isSelected}
                tabIndex={index === activeIndex ? 0 : -1}
                $selected={isSelected}
                onClick={() => choose(index)}
                onMouseEnter={() => setActiveIndex(index)}
              >
                {option.icon && (
                  <IconTile $selected={isSelected} aria-hidden>
                    <option.icon size={16} strokeWidth={2.2} />
                  </IconTile>
                )}
                <OptionText>
                  <strong>{option.label}</strong>
                  {option.description && <span>{option.description}</span>}
                </OptionText>
                {isSelected && <Check size={18} strokeWidth={2.6} aria-hidden />}
              </Option>
            );
          })}
        </Menu>
      )}
    </Root>
  );
}

const pop = keyframes`
  from { opacity: 0; transform: translateY(-4px) scale(0.97); }
  to   { opacity: 1; transform: translateY(0) scale(1); }
`;

const Root = styled.div`
  position: relative;
`;

const Trigger = styled.button`
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 38px;
  padding: 0 10px 0 12px;
  border: 1px solid ${({ $open, theme }) => ($open ? theme.colors.accent : theme.colors.border)};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: 14px;
  font-weight: 700;
  letter-spacing: -0.02em;
  white-space: nowrap;
  color: ${({ $open, theme }) => ($open ? theme.colors.accent : theme.colors.textPrimary)};
  background: ${({ $open, theme }) => ($open ? theme.colors.accentSoft : theme.colors.surface)};
  transition:
    background ${({ theme }) => theme.motion.fast},
    border-color ${({ theme }) => theme.motion.fast},
    color ${({ theme }) => theme.motion.fast},
    transform ${({ theme }) => theme.motion.fast};

  > svg:first-child {
    color: ${({ theme }) => theme.colors.accent};
  }

  &:active {
    transform: scale(0.97);
  }

  &:focus-visible {
    outline: 2px solid ${({ theme }) => theme.colors.accent};
    outline-offset: 2px;
  }
`;

const Chevron = styled(ChevronDown)`
  color: ${({ theme }) => theme.colors.textTertiary};
  transform: rotate(${({ $open }) => ($open ? '180deg' : '0deg')});
  transition: transform ${({ theme }) => theme.motion.normal};
`;

const Menu = styled.ul`
  position: absolute;
  top: calc(100% + 8px);
  ${({ $align }) => ($align === 'left' ? 'left: 0;' : 'right: 0;')}
  z-index: 50;
  width: 264px;
  max-width: calc(100vw - 40px);
  padding: 6px;
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.surface};
  box-shadow:
    0 2px 6px rgba(17, 17, 17, 0.06),
    0 12px 32px -8px rgba(17, 17, 17, 0.2);
  transform-origin: ${({ $align }) => ($align === 'left' ? 'top left' : 'top right')};
  animation: ${pop} 160ms cubic-bezier(0.2, 0, 0, 1);

  @media (prefers-reduced-motion: reduce) {
    animation: none;
  }
`;

const Option = styled.li`
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 52px;
  padding: 8px 10px;
  border-radius: ${({ theme }) => theme.radius.md};
  cursor: pointer;
  outline: none;
  transition: background ${({ theme }) => theme.motion.fast};

  > svg {
    flex-shrink: 0;
    color: ${({ theme }) => theme.colors.accent};
  }

  &:hover,
  &:focus-visible {
    background: ${({ theme }) => theme.colors.surfaceMuted};
  }

  &:focus-visible {
    box-shadow: inset 0 0 0 2px ${({ theme }) => theme.colors.accent};
  }
`;

const IconTile = styled.span`
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  color: ${({ $selected, theme }) => ($selected ? theme.colors.onAccent : theme.colors.accent)};
  background: ${({ $selected, theme }) => ($selected ? theme.colors.accent : theme.colors.accentSoft)};
  transition: background ${({ theme }) => theme.motion.fast};
`;

const OptionText = styled.span`
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;

  strong {
    font-size: 14px;
    font-weight: 700;
    letter-spacing: -0.02em;
    color: ${({ theme }) => theme.colors.textPrimary};
  }

  span {
    font-size: 12px;
    line-height: 1.4;
    color: ${({ theme }) => theme.colors.textSecondary};
    word-break: keep-all;
  }
`;
