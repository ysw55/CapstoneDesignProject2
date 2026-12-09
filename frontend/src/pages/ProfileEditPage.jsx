import React, { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import styled from 'styled-components';
import { Camera, Check, ChevronLeft, Trash2 } from 'lucide-react';
import Button from '../components/common/Button';
import PhotoCropper from '../components/common/PhotoCropper';
import ProfileAvatar from '../components/common/ProfileAvatar';
import BookThemeBanner from '../components/bookTheme/BookThemeBanner';
import { fetchMyBookThemes } from '../api/books';
import { BACKGROUNDS, FRAME_ITEMS } from '../utils/shopItems';
import { useAuth } from '../context/AuthContext';

/** 프로필 > 프로필 꾸미기 (/profile/edit) — 배경색·사진·테두리 장식·책 완독 테마 선택 후 서버에 저장 */
export default function ProfileEditPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, updateProfileSkin } = useAuth();
  const [bg, setBg] = useState(user?.profileBackgroundColor ?? null);
  const [image, setImage] = useState(user?.profileImage ?? null);
  const [frame, setFrame] = useState(user?.profileFrame ?? null);
  const [bookThemeId, setBookThemeId] = useState(user?.bookTheme?.themeId ?? null);
  const [themes, setThemes] = useState(null); // null = 불러오는 중
  const [themesError, setThemesError] = useState(false);
  const ownedFrames = FRAME_ITEMS.filter((i) => user?.ownedItems?.includes(i.code));
  const [cropFile, setCropFile] = useState(null);
  const fileRef = useRef(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const loadThemes = () => {
    setThemesError(false);
    fetchMyBookThemes()
      .then(setThemes)
      .catch(() => {
        setThemes([]);
        setThemesError(true);
      });
  };
  useEffect(loadThemes, []);

  // AI 가 표지를 읽어 테마를 만드는 중이면 잠시 뒤 다시 불러온다 (5초 간격, 최대 3분)
  const generating = themes?.some((t) => t.generating);
  const polls = useRef(0);
  useEffect(() => {
    if (!generating || polls.current >= 36) return undefined;
    const timer = setTimeout(() => {
      polls.current += 1;
      fetchMyBookThemes().then(setThemes).catch(() => {});
    }, 5000);
    return () => clearTimeout(timer);
  }, [generating, themes]);

  const selectedTheme = themes?.find((t) => t.themeId === bookThemeId) ?? (bookThemeId === user?.bookTheme?.themeId ? user.bookTheme : null);

  // 테두리 장식과 책 완독 테마는 하나만: 하나를 고르면 다른 쪽은 해제
  const chooseFrame = (code) => {
    setFrame(code);
    if (code) setBookThemeId(null);
  };
  const chooseTheme = (id) => {
    setBookThemeId(id);
    if (id) setFrame(null);
  };

  const handleBack = () => (location.key === 'default' ? navigate('/profile', { replace: true }) : navigate(-1));

  const handlePickPhoto = (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) return setError('이미지 파일만 올릴 수 있어요.');
    setError('');
    setCropFile(file); // 자르기 화면에서 보일 부분을 고른 뒤 적용
  };

  const handleSave = async () => {
    setSaving(true);
    setError('');
    try {
      await updateProfileSkin(bg, image, frame, bookThemeId);
      handleBack();
    } catch (e) {
      setError(e?.message || '저장하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setSaving(false);
    }
  };

  const renderSwatches = (colors, value, onChange, label) => (
    <>
    <Swatches role="radiogroup" aria-label={label}>
      <Swatch type="button" $empty aria-label="없음" aria-checked={value === null} role="radio" onClick={() => onChange(null)}>
        {value === null && <Check size={16} strokeWidth={3} />}
      </Swatch>
      {colors.map((c) => (
        <Swatch key={c} type="button" role="radio" aria-label={c} aria-checked={value === c} $color={c} onClick={() => onChange(c)}>
          {value === c && <Check size={16} strokeWidth={3} color={c === '#FFFFFF' || c === '#FDE68A' ? '#212529' : '#fff'} />}
        </Swatch>
      ))}
    </Swatches>
    {colors.length === 0 && <Empty>산 색이 없어요. 프로필 &gt; 상점에서 50P에 구할 수 있어요.</Empty>}
    </>
  );

  return (
    <>
      <TopBar>
        <IconBtn type="button" aria-label="뒤로 가기" onClick={handleBack}>
          <ChevronLeft size={26} strokeWidth={2} />
        </IconBtn>
        <TopTitle>프로필 꾸미기</TopTitle>
        <span aria-hidden style={{ width: 44 }} />
      </TopBar>

      <Content>
        <Preview $withBanner={!!selectedTheme}>
          {selectedTheme && <PreviewBanner theme={selectedTheme} height={110} rounded={false} showTitle />}
          <ProfileAvatar
            name={user.username}
            background={bg ?? undefined}
            image={image ?? undefined}
            frame={frame ?? undefined}
            bookTheme={selectedTheme ?? undefined}
            size={96}
          />
          <strong>{user.username}</strong>
          {selectedTheme && <ThemeCaption>『{selectedTheme.bookTitle}』 완독 테마 · {selectedTheme.themeName}</ThemeCaption>}
          <PhotoActions>
            <Button type="button" $variant="secondary" onClick={() => fileRef.current?.click()}>
              <Camera size={16} strokeWidth={2.2} aria-hidden />
              {image ? '사진 바꾸기' : '사진 올리기'}
            </Button>
            {image && (
              <Button type="button" $variant="secondary" onClick={() => setImage(null)}>
                <Trash2 size={16} strokeWidth={2.2} aria-hidden />
                삭제
              </Button>
            )}
          </PhotoActions>
          <input ref={fileRef} type="file" accept="image/*" hidden onChange={handlePickPhoto} />
        </Preview>

        <Section>
          <h3>프로필 배경색</h3>
          {renderSwatches(BACKGROUNDS, bg, setBg, '프로필 배경색')}
          {selectedTheme && !image && (
            <Empty>책 완독 테마를 쓰는 동안은 프로필 배경도 책 표지로 채워져요.</Empty>
          )}
        </Section>

        <Section>
          <h3>테두리 장식</h3>
          {ownedFrames.length === 0 ? (
            <Empty>
              산 장식이 없어요. 프로필 &gt; 상점에서 포인트로 구할 수 있어요.
            </Empty>
          ) : (
            <Swatches role="radiogroup" aria-label="테두리 장식">
              <Swatch type="button" $empty role="radio" aria-label="없음" aria-checked={frame === null} onClick={() => chooseFrame(null)}>
                {frame === null && <Check size={16} strokeWidth={3} />}
              </Swatch>
              {ownedFrames.map((i) => (
                <Swatch key={i.code} type="button" role="radio" aria-label={i.name} aria-checked={frame === i.code} $color={i.color} onClick={() => chooseFrame(i.code)}>
                  {frame === i.code && <Check size={16} strokeWidth={3} color={i.color === '#FFFFFF' ? '#212529' : '#fff'} />}
                </Swatch>
              ))}
            </Swatches>
          )}
        </Section>

        <Section>
          <h3>책 완독</h3>
          {themes === null ? (
            <Empty aria-busy="true">완독한 책의 테마를 불러오고 있어요…</Empty>
          ) : themesError ? (
            <Empty>
              테마를 불러오지 못했어요.{' '}
              <RetryLink type="button" onClick={loadThemes}>
                다시 시도
              </RetryLink>
            </Empty>
          ) : themes.length === 0 ? (
            <Empty>책을 완독 인증하면 책 표지 감성의 프로필 테마가 열려요.</Empty>
          ) : (
            <>
              <ThemeGrid role="radiogroup" aria-label="책 완독 테마">
                <ThemeOption
                  type="button"
                  role="radio"
                  aria-checked={bookThemeId === null}
                  $selected={bookThemeId === null}
                  onClick={() => chooseTheme(null)}
                >
                  <NoneThumb>없음</NoneThumb>
                  <ThemeLabel>
                    <strong>적용 안 함</strong>
                  </ThemeLabel>
                </ThemeOption>
                {themes.map((t) => (
                  <ThemeOption
                    key={t.themeId}
                    type="button"
                    role="radio"
                    aria-checked={bookThemeId === t.themeId}
                    aria-label={`${t.bookTitle} 완독 테마 ${t.themeName}`}
                    $selected={bookThemeId === t.themeId}
                    onClick={() => chooseTheme(t.themeId)}
                  >
                    <BookThemeBanner theme={t} height={64} rounded={false}>
                      {bookThemeId === t.themeId && (
                        <CheckBadge>
                          <Check size={14} strokeWidth={3} />
                        </CheckBadge>
                      )}
                      {t.generating && <MakingBadge>AI가 표지를 읽는 중…</MakingBadge>}
                    </BookThemeBanner>
                    <ThemeLabel>
                      <strong>{t.themeName}</strong>
                      <span>{t.bookTitle}</span>
                    </ThemeLabel>
                  </ThemeOption>
                ))}
              </ThemeGrid>
              <Empty>
                {generating
                  ? 'AI가 완독한 책 표지로 테마를 만들고 있어요. 잠시 뒤 자동으로 바뀌어요. '
                  : ''}
                테두리 장식과 책 완독 테마는 하나만 고를 수 있어요.
              </Empty>
            </>
          )}
        </Section>

        {error && <ErrorText role="alert">{error}</ErrorText>}
        <Button type="button" $variant="primary" $block disabled={saving} onClick={handleSave}>
          {saving ? '저장 중…' : '저장하기'}
        </Button>
      </Content>

      {cropFile && (
        <PhotoCropper
          file={cropFile}
          onCancel={() => setCropFile(null)}
          onDone={(dataUrl) => {
            setImage(dataUrl);
            setCropFile(null);
          }}
        />
      )}
    </>
  );
}

const TopBar = styled.header`
  position: sticky;
  top: env(safe-area-inset-top, 0px);
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 ${({ theme }) => theme.space(2)};
  background: ${({ theme }) => theme.colors.background};
`;

const IconBtn = styled.button`
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 50%;
`;

const TopTitle = styled.h1`
  font-size: ${({ theme }) => theme.fontSize.lg};
  font-weight: 800;
`;

const Content = styled.div`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(5)};
  padding: ${({ theme }) => theme.space(2)} ${({ theme }) => theme.layout.gutter} ${({ theme }) => theme.space(8)};
`;

const Preview = styled.div`
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  align-items: ${({ $withBanner }) => ($withBanner ? 'flex-start' : 'center')}; /* 배너 오른쪽 아래 제목과 겹치지 않게 */
  gap: ${({ theme }) => theme.space(3)};
  padding: ${({ theme }) => theme.space(6)};
  padding-top: ${({ $withBanner, theme }) => ($withBanner ? '62px' : theme.space(6))};
  border: 1px solid ${({ theme }) => theme.colors.border};
  border-radius: ${({ theme }) => theme.radius.lg};
  background: ${({ theme }) => theme.colors.surface};
`;

const PhotoActions = styled.div`
  display: flex;
  gap: ${({ theme }) => theme.space(2)};

  button {
    height: 40px;
    padding: 0 ${({ theme }) => theme.space(4)};
    font-size: 13px;
  }
`;

const Section = styled.section`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(3)};

  h3 {
    font-size: 14px;
    font-weight: 700;
  }
`;

const Swatches = styled.div`
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
`;

const Swatch = styled.button`
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: 1px solid ${({ theme }) => theme.colors.border};
  background: ${({ $color, theme }) => $color ?? theme.colors.surfaceMuted};
  ${({ $empty, theme }) => $empty && `color: ${theme.colors.textSecondary};`}
`;

const Empty = styled.p`
  font-size: 13px;
  color: ${({ theme }) => theme.colors.textSecondary};
`;

const ErrorText = styled.p`
  font-size: 13px;
  color: ${({ theme }) => theme.colors.danger};
`;

/* 미리보기 위쪽에 깔리는 배너 — 아바타가 배너 아래 끝에 걸치도록 */
const PreviewBanner = styled(BookThemeBanner)`
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
`;

const ThemeCaption = styled.p`
  margin-top: -${({ theme }) => theme.space(2)};
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textSecondary};
  text-align: inherit;
  word-break: keep-all;
`;

const ThemeGrid = styled.div`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
`;

const ThemeOption = styled.button`
  display: flex;
  flex-direction: column;
  overflow: hidden;
  text-align: left;
  border-radius: ${({ theme }) => theme.radius.md};
  border: 2px solid ${({ $selected, theme }) => ($selected ? theme.colors.accent : theme.colors.border)};
  background: ${({ theme }) => theme.colors.surface};
  transition: border-color ${({ theme }) => theme.motion.fast};
`;

const NoneThumb = styled.span`
  display: grid;
  place-items: center;
  height: 64px;
  font-size: 13px;
  font-weight: 600;
  color: ${({ theme }) => theme.colors.textSecondary};
  background: ${({ theme }) => theme.colors.surfaceMuted};
`;

const ThemeLabel = styled.span`
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 10px 10px;
  min-width: 0;

  strong,
  span {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }

  strong {
    font-size: 13px;
    font-weight: 700;
  }

  span {
    font-size: 11px;
    color: ${({ theme }) => theme.colors.textSecondary};
  }
`;

const CheckBadge = styled.span`
  position: absolute;
  top: 6px;
  right: 6px;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  color: ${({ theme }) => theme.colors.onAccent};
  background: ${({ theme }) => theme.colors.accent};
  box-shadow: 0 0 0 2px ${({ theme }) => theme.colors.surface};
`;

const MakingBadge = styled.span`
  position: absolute;
  left: 6px;
  bottom: 6px;
  padding: 2px 8px;
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: 10px;
  font-weight: 700;
  color: #ffffff;
  background: rgba(0, 0, 0, 0.55);
`;

const RetryLink = styled.button`
  font-size: 13px;
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
  text-decoration: underline;
`;
