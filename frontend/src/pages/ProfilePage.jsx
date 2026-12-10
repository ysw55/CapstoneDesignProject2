import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import styled from 'styled-components';
import { BadgeCheck, ChevronRight, Coins, LogIn, Palette, Settings } from 'lucide-react';
import ScreenHeader from '../components/common/ScreenHeader';
import { IconButton } from '../components/common/IconButton';
import Button from '../components/common/Button';
import ProfileAvatar from '../components/common/ProfileAvatar';
import ProfileCard, { CardHint } from '../components/profile/ProfileCard';
import SocialLoginButtons from '../components/auth/SocialLoginButtons';
import { useAuth } from '../context/AuthContext';
import { fetchMyQuotes } from '../api/quotes';

export default function ProfilePage() {
  const navigate = useNavigate();
  const { user, status, isLoggedIn, openLogin, refreshUser } = useAuth();

  // 적용한 책 완독 테마가 백그라운드에서 AI 테마로 바뀌었을 수 있으니 화면에 올 때 내 정보를 새로
  useEffect(() => {
    if (isLoggedIn) refreshUser();
  }, [isLoggedIn, refreshUser]);

  // '내가 올린 글' 메뉴에 보여 줄 개수 (가볍게 1건만 요청해 전체 수만 읽어요). 실패하면 개수 없이 보여요
  const [myQuoteCount, setMyQuoteCount] = useState(null);
  const userId = user?.userId;
  useEffect(() => {
    if (!isLoggedIn) return undefined;
    let alive = true;
    fetchMyQuotes({ page: 0, size: 1 })
      .then((res) => alive && setMyQuoteCount(res.totalElements))
      .catch(() => alive && setMyQuoteCount(null));
    return () => {
      alive = false;
    };
  }, [isLoggedIn, userId]);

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
            <ProfileCard
              name={user.username}
              subtitle={user.email}
              skin={user}
              onClick={() => navigate('/profile/edit')}
              ariaLabel="프로필 꾸미기"
              footer={
                <CardHint>
                  <Palette size={12} strokeWidth={2.2} aria-hidden /> 눌러서 프로필 꾸미기
                </CardHint>
              }
            />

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
                독후감 200자로 +50P와 새 스킨 받기
              </span>
              <ChevronRight size={20} strokeWidth={2} aria-hidden />
            </LinkRow>

            <LinkRow type="button" onClick={() => navigate('/profile/my-quotes')}>
              <span>
                <strong>내가 올린 글</strong>
                {myQuoteCount === null ? '커뮤니티에 남긴 내 문장 모아 보기' : `커뮤니티에 남긴 문장 ${myQuoteCount}개 모아 보기`}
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
