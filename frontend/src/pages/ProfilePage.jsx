import React, { useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import styled from 'styled-components';
import { BadgeCheck, ChevronRight, Coins, LogIn, Palette, Settings } from 'lucide-react';
import ScreenHeader from '../components/common/ScreenHeader';
import { IconButton } from '../components/common/IconButton';
import Button from '../components/common/Button';
import ProfileAvatar from '../components/common/ProfileAvatar';
import BookThemeBanner from '../components/bookTheme/BookThemeBanner';
import SocialLoginButtons from '../components/auth/SocialLoginButtons';
import { useAuth } from '../context/AuthContext';

export default function ProfilePage() {
  const navigate = useNavigate();
  const { user, status, isLoggedIn, openLogin, refreshUser } = useAuth();

  // 적용한 책 완독 테마가 백그라운드에서 AI 테마로 바뀌었을 수 있으니 화면에 올 때 내 정보를 새로
  useEffect(() => {
    if (isLoggedIn) refreshUser();
  }, [isLoggedIn, refreshUser]);

  return (
    <>
      <ScreenHeader
        title="프로필"
        right={
          <IconButton aria-label="설정" onClick={() => navigate('/profile/settings')}>
            <Settings size={22} strokeWidth={1.8} />
          </IconButton>
        }
      />

      <Content>
        {status === 'restoring' ? (
          <Card aria-busy="true">
            <Muted>로그인 정보를 확인하고 있어요…</Muted>
          </Card>
        ) : isLoggedIn ? (
          <>
            {user.bookTheme ? (
              /* 책 완독 테마: 표지 그림 배너 + 책 제목, 배너에 걸친 아바타 */
              <ThemedCard type="button" aria-label="프로필 꾸미기" onClick={() => navigate('/profile/edit')}>
                <BookThemeBanner theme={user.bookTheme} height={132} rounded={false} showTitle />
                <ThemedBody>
                  <AvatarSlot>
                    <ProfileAvatar
                      name={user.username}
                      background={user.profileBackgroundColor}
                      border={user.profileBorderColor}
                      image={user.profileImage}
                      bookTheme={user.bookTheme}
                      size={84}
                    />
                  </AvatarSlot>
                  <ThemedName>{user.username}</ThemedName>
                  <Muted>{user.email}</Muted>
                  <ThemeBook $accent={user.bookTheme.spec?.accentColor}>
                    『{user.bookTheme.bookTitle}』 완독 테마 · {user.bookTheme.themeName}
                  </ThemeBook>
                  <SkinHint>
                    <Palette size={12} strokeWidth={2.2} aria-hidden /> 눌러서 프로필 꾸미기
                  </SkinHint>
                </ThemedBody>
              </ThemedCard>
            ) : (
              /* 완독 보상 스킨이 적용된 프로필 카드 */
              <SkinCard
                as="button"
                type="button"
                aria-label="프로필 꾸미기"
                onClick={() => navigate('/profile/edit')}
                $bg={user.profileBackgroundColor}
                $border={user.profileBorderColor}
              >
                <ProfileAvatar
                  name={user.username}
                  background={user.profileBackgroundColor}
                  border={user.profileBorderColor}
                  image={user.profileImage}
                  frame={user.profileFrame}
                  size={64}
                />
                <Name>{user.username}</Name>
                <Muted>{user.email}</Muted>
                <SkinHint>
                  <Palette size={12} strokeWidth={2.2} aria-hidden /> 눌러서 프로필 꾸미기
                </SkinHint>
              </SkinCard>
            )}

            <Stats>
              <Stat>
                <Coins size={18} strokeWidth={2} aria-hidden />
                <StatValue>{user.rewardPoint.toLocaleString('ko-KR')}P</StatValue>
                <StatLabel>보상 포인트</StatLabel>
              </Stat>
              <Stat>
                <BadgeCheck size={18} strokeWidth={2} aria-hidden />
                <StatValue>{user.completedBookCount}권</StatValue>
                <StatLabel>완독 인증</StatLabel>
              </Stat>
            </Stats>

            <LinkRow type="button" onClick={() => navigate('/books/certify')}>
              <span>
                <strong>완독 인증하기</strong>
                독후감 200자로 +100P와 새 스킨 받기
              </span>
              <ChevronRight size={20} strokeWidth={2} aria-hidden />
            </LinkRow>

            <LinkRow type="button" onClick={() => navigate('/profile/activity')}>
              <span>
                <strong>좋아요 · 저장한 문장</strong>
                커뮤니티에서 하트·북마크한 문장 모아 보기
              </span>
              <ChevronRight size={20} strokeWidth={2} aria-hidden />
            </LinkRow>

            <LinkRow type="button" onClick={() => navigate('/profile/shop')}>
              <span>
                <strong>상점</strong>
                모은 포인트로 사용할 수 있는 곳
              </span>
              <ChevronRight size={20} strokeWidth={2} aria-hidden />
            </LinkRow>
          </>
        ) : (
          <Card>
            <ProfileAvatar name="?" size={64} />
            <Name>로그인이 필요해요</Name>
            <Muted>완독 인증 보상과 프로필 스킨은 계정에 저장돼요</Muted>
            <Button type="button" $variant="primary" $block onClick={() => openLogin()}>
              <LogIn size={18} strokeWidth={2.2} aria-hidden />
              로그인 / 회원가입
            </Button>
            <SocialWrap>
              <SocialLoginButtons compact />
            </SocialWrap>
          </Card>
        )}
      </Content>
    </>
  );
}

const Content = styled.div`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};
  padding: 0 ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(8)};
`;

const Card = styled.section`
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
  padding: ${({ theme }) => `${theme.space(8)} ${theme.space(5)} ${theme.space(5)}`};
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  text-align: center;
  background: ${({ theme }) => theme.colors.surface};

  > button {
    margin-top: ${({ theme }) => theme.space(4)};
  }
`;

/* 보상 스킨 색을 은은하게 깔아 주는 카드 */
const SkinCard = styled(Card)`
  border-color: ${({ $border, theme }) => $border ?? theme.colors.border};
  background:
    linear-gradient(180deg, ${({ $bg }) => ($bg ? `${$bg}1F` : 'transparent')} 0%, transparent 70%),
    ${({ theme }) => theme.colors.surface};
  width: 100%;
  cursor: pointer;
  transition: transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: scale(0.98);
  }
`;

/* 책 완독 테마 카드 — 배너가 카드 위쪽을 꽉 채우고, 아바타가 배너 아래 끝에 걸친다 */
const ThemedCard = styled.button`
  display: flex;
  flex-direction: column;
  width: 100%;
  overflow: hidden;
  text-align: left;
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.surface};
  cursor: pointer;
  transition: transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: scale(0.98);
  }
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

const SocialWrap = styled.div`
  width: 100%;
  margin-top: ${({ theme }) => theme.space(1)};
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
`;

const SkinHint = styled.p`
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

const Stats = styled.div`
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: ${({ theme }) => theme.space(3)};
`;

const Stat = styled.div`
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: ${({ theme }) => theme.space(4)};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.backgroundAlt};

  svg {
    margin-bottom: 4px;
    color: ${({ theme }) => theme.colors.accent};
  }
`;

const StatValue = styled.span`
  font-size: ${({ theme }) => theme.fontSize.xl};
  font-weight: 800;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
`;

const StatLabel = styled.span`
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textSecondary};
`;

const LinkRow = styled.button`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(3)};
  width: 100%;
  padding: ${({ theme }) => theme.space(4)};
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  text-align: left;
  background: ${({ theme }) => theme.colors.surface};
  transition: transform ${({ theme }) => theme.motion.fast};

  span {
    display: flex;
    flex-direction: column;
    flex: 1;
    font-size: 12.5px;
    color: ${({ theme }) => theme.colors.textSecondary};
  }

  strong {
    font-size: 15px;
    font-weight: 700;
    color: ${({ theme }) => theme.colors.textPrimary};
  }

  > svg {
    color: ${({ theme }) => theme.colors.textTertiary};
  }

  &:active {
    transform: scale(0.98);
  }
`;
