import React from 'react';
import styled, { css } from 'styled-components';
import ProfileAvatar from '../common/ProfileAvatar';
import BookThemeBanner from '../bookTheme/BookThemeBanner';

/**
 * 프로필 카드 — 내 프로필 탭과 다른 사람 프로필 화면이 함께 써요.
 * - 책 완독 테마를 쓰면: 표지 그림 배너 + 책 제목, 배너에 걸친 아바타
 * - 아니면: 완독 보상 스킨 색을 은은하게 깐 카드
 *
 * @param skin     { profileBackgroundColor, profileBorderColor, profileImage, profileFrame, bookTheme }
 * @param subtitle 이름 아래 한 줄 (내 프로필은 이메일, 다른 사람은 소개)
 * @param onClick  있으면 카드 전체가 버튼(눌림 효과), 없으면 그냥 보여 주기만 해요
 * @param footer   카드 맨 아래에 붙일 것 (예: '눌러서 프로필 꾸미기')
 */
export default function ProfileCard({ name, subtitle, skin = {}, onClick, ariaLabel, footer }) {
  const clickable = Boolean(onClick);
  const buttonProps = clickable ? { as: 'button', type: 'button', onClick, 'aria-label': ariaLabel } : {};
  const theme = skin.bookTheme;

  if (theme) {
    return (
      <ThemedCard {...buttonProps} $clickable={clickable}>
        <BookThemeBanner theme={theme} height={132} rounded={false} showTitle />
        <ThemedBody>
          <AvatarSlot>
            <ProfileAvatar
              name={name}
              background={skin.profileBackgroundColor}
              border={skin.profileBorderColor}
              image={skin.profileImage}
              bookTheme={theme}
              size={84}
            />
          </AvatarSlot>
          <ThemedName>{name}</ThemedName>
          {subtitle && <Muted>{subtitle}</Muted>}
          <ThemeBook $accent={theme.spec?.accentColor}>
            『{theme.bookTitle}』 완독 테마 · {theme.themeName}
          </ThemeBook>
          {footer}
        </ThemedBody>
      </ThemedCard>
    );
  }

  return (
    <SkinCard {...buttonProps} $clickable={clickable} $bg={skin.profileBackgroundColor} $border={skin.profileBorderColor}>
      <ProfileAvatar
        name={name}
        background={skin.profileBackgroundColor}
        border={skin.profileBorderColor}
        image={skin.profileImage}
        frame={skin.profileFrame}
        size={64}
      />
      <Name>{name}</Name>
      {subtitle && <Muted>{subtitle}</Muted>}
      {footer}
    </SkinCard>
  );
}

/** 카드 아래의 작은 알약 모양 안내 ('눌러서 프로필 꾸미기' 등) */
export const CardHint = styled.p`
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: ${({ theme }) => theme.space(2)};
  padding: 4px 10px;
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: 12px;
  font-weight: 600;
  color: ${({ theme }) => theme.colors.accent};
  background: ${({ theme }) => theme.colors.accentSoft};
`;

const pressable = css`
  cursor: pointer;
  transition: transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: scale(0.98);
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
`;

/* 보상 스킨 색을 은은하게 깔아 주는 카드 */
const SkinCard = styled.section`
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
  width: 100%;
  padding: ${({ theme }) => `${theme.space(8)} ${theme.space(5)} ${theme.space(5)}`};
  border: 1px solid ${({ $border, theme }) => $border ?? theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  text-align: center;
  background:
    linear-gradient(180deg, ${({ $bg }) => ($bg ? `${$bg}1F` : 'transparent')} 0%, transparent 70%),
    ${({ theme }) => theme.colors.surface};
  ${({ $clickable }) => $clickable && pressable}
`;

/* 책 완독 테마 카드 — 배너가 카드 위쪽을 꽉 채우고, 아바타가 배너 아래 끝에 걸친다 */
const ThemedCard = styled.section`
  display: flex;
  flex-direction: column;
  width: 100%;
  overflow: hidden;
  text-align: left;
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.surface};
  ${({ $clickable }) => $clickable && pressable}
`;

const ThemedBody = styled.div`
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  padding: 0 ${({ theme }) => theme.space(5)} ${({ theme }) => theme.space(5)};
`;

const AvatarSlot = styled.div`
  position: relative;
  z-index: 1;
  margin-top: -46px; /* 배너에 반쯤 걸치게 */
  margin-bottom: ${({ theme }) => theme.space(1)};
  margin-left: 4px;
`;

const ThemedName = styled.h2`
  font-size: ${({ theme }) => theme.fontSize.xl};
  font-weight: 800;
  letter-spacing: -0.03em;
`;

/* 책 제목: 포인트 색 점 + 보조 글자색 (다크 모드에서도 카드 글자색 기준으로 읽힘) */
const ThemeBook = styled.p`
  margin-top: 2px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
  font-size: 12px;
  font-weight: 600;
  color: ${({ theme }) => theme.colors.textSecondary};
  word-break: keep-all;

  &::before {
    content: '';
    flex-shrink: 0;
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: ${({ $accent, theme }) => $accent ?? theme.colors.accent};
  }
`;

const Name = styled.h2`
  margin-top: ${({ theme }) => theme.space(2)};
  font-size: ${({ theme }) => theme.fontSize.xl};
  font-weight: 800;
  letter-spacing: -0.03em;
`;

const Muted = styled.p`
  font-size: 13px;
  color: ${({ theme }) => theme.colors.textSecondary};
  word-break: keep-all;
`;
