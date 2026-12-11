import React, { useEffect, useRef, useState } from 'react';
import { Navigate, useLocation, useNavigate, useParams } from 'react-router-dom';
import styled, { keyframes } from 'styled-components';
import { Globe, Loader2, Sparkles } from 'lucide-react';
import FormScreen, { Counter, Field, Label, LabelRow, Textarea } from '../components/form/FormScreen';
import LoadingScreen from '../components/common/LoadingScreen';
import { ConfirmDialog } from '../components/common/Modal';
import Toast from '../components/common/Toast';
import BookPicker, { initialBookPick, resolveBookPick } from '../components/form/BookPicker';
import { fetchQuote, suggestQuote } from '../api/quotes';
import { isMyPost, mapQuote, useAppData } from '../context/AppDataContext';
import useFlashToast from '../hooks/useFlashToast';
import { TAG_OPTIONS } from '../mockData';

const QUOTE_MAX = 300;

/** 커뮤니티 글쓰기 / 수정 (/posts/new, /posts/:postId/edit) — 서버 데이터가 준비된 뒤 폼을 연다 */
export default function PostFormPage() {
  const { postId } = useParams();
  const { feedStatus, shelfStatus, findPost, showPostsOutsideFeed } = useAppData();
  const found = postId ? findPost(Number(postId)) : null;
  // 피드(최신 30개)에 없는 오래된 글이면 서버에서 하나만 불러온다 — 'loading' | 'missing'
  const [lookup, setLookup] = useState(null);
  const needLookup = Boolean(postId) && feedStatus !== 'loading' && !found;

  useEffect(() => {
    if (!needLookup || lookup) return;
    setLookup('loading');
    fetchQuote(postId)
      .then((res) => {
        showPostsOutsideFeed([mapQuote(res)]);
        setLookup(null);
      })
      .catch(() => setLookup('missing'));
  }, [needLookup, lookup, postId, showPostsOutsideFeed]);

  // 주소로 바로 들어온 경우 피드·책장을 불러올 때까지 대기 (폼 초기값이 비지 않도록)
  if ((postId && feedStatus === 'loading') || shelfStatus === 'loading') return <LoadingScreen />;
  if (needLookup && lookup !== 'missing') return <LoadingScreen />;

  // 없는 글이거나 남의 글이면 수정 불가
  if (postId && (!found || !isMyPost(found))) return <Navigate to="/" replace />;

  return <PostForm editing={found ?? null} />;
}

function PostForm({ editing }) {
  const navigate = useNavigate();
  // '내가 올린 글' 처럼 다른 화면에서 수정하러 왔으면 저장 뒤 그 화면으로 돌아간다
  const returnTo = useLocation().state?.returnTo ?? '/';
  const { books, addPost, updatePost } = useAppData();
  const isEdit = Boolean(editing);
  const [error, setError] = useState(null);

  const [form, setForm] = useState(() =>
    editing
      ? {
          // 수정: 책장에 같은 책이 있으면 '책장에서 고르기' 상태로 연다
          ...initialBookPick(books, { title: editing.bookTitle, author: editing.author }),
          quote: editing.quote,
          tagLabel: editing.tag.label,
        }
      : { ...initialBookPick(books), quote: '', tagLabel: '' }
  );
  const [saving, setSaving] = useState(false);

  const set = (patch) => {
    setError(null);
    setForm((f) => ({ ...f, ...patch }));
  };

  // 어느 방식이든 최종적으로 쓰는 책 정보
  const { title: bookTitle, author } = resolveBookPick(books, form);
  const canSubmit = bookTitle && author && form.quote.trim() && form.tagLabel;

  /* ── AI 작성: 책과 상황 태그를 고르면 어울리는 한 줄을 받아 입력창에 채워요 ── */
  const quoteRef = useRef(null);
  const [suggesting, setSuggesting] = useState(false);
  const [confirmOverwrite, setConfirmOverwrite] = useState(false);
  const [toast, showToast] = useFlashToast();
  const canSuggest = Boolean(bookTitle && form.tagLabel) && !suggesting && !saving;

  const requestSuggestion = async () => {
    setConfirmOverwrite(false);
    setSuggesting(true);
    try {
      const { suggestion } = await suggestQuote({ bookTitle, author: author || undefined, tagLabel: form.tagLabel });
      set({ quote: suggestion.slice(0, QUOTE_MAX) });
      // 바로 고쳐 쓸 수 있도록 입력창 끝에 커서를 둬요
      requestAnimationFrame(() => {
        const el = quoteRef.current;
        if (!el) return;
        el.focus();
        el.setSelectionRange(el.value.length, el.value.length);
      });
    } catch (err) {
      showToast(err.message);
    } finally {
      setSuggesting(false);
    }
  };

  // 이미 적어 둔 문장이 있으면 덮어쓰기 전에 한 번 물어봐요
  const handleSuggest = () => {
    if (!canSuggest) return;
    if (form.quote.trim()) setConfirmOverwrite(true);
    else requestSuggestion();
  };

  const handleSubmit = async () => {
    setSaving(true);
    setError(null);
    const post = {
      bookTitle,
      author,
      quote: form.quote.trim(),
      tag: TAG_OPTIONS.find((t) => t.label === form.tagLabel),
    };
    try {
      if (isEdit) await updatePost(editing.id, post);
      else await addPost(post);
      navigate(isEdit ? returnTo : '/', { replace: true, state: { toast: isEdit ? '글을 수정했어요' : '커뮤니티에 공유했어요' } });
    } catch (err) {
      setError(err.message);
      setSaving(false);
    }
  };

  return (
    <FormScreen
      title={isEdit ? '글 수정' : '커뮤니티에 공유'}
      submitLabel={isEdit ? '수정 완료' : '공유하기'}
      onSubmit={handleSubmit}
      canSubmit={canSubmit}
      saving={saving}
      hint="책, 상황 태그, 한 줄을 모두 입력해 주세요"
      fallbackPath="/"
      errorMessage={error}
    >
      <BookPicker books={books} value={form} onChange={set} />

      <Field as="fieldset">
        <Label as="legend">어떤 순간에 읽으면 좋을까요?</Label>
        <TagGrid>
          {TAG_OPTIONS.map((tag) => {
            const selected = form.tagLabel === tag.label;
            return (
              <TagOption key={tag.label} $selected={selected}>
                <input
                  type="radio"
                  name="tag"
                  value={tag.label}
                  checked={selected}
                  onChange={() => set({ tagLabel: tag.label })}
                />
                <span aria-hidden>{tag.emoji}</span>
                {tag.label}
              </TagOption>
            );
          })}
        </TagGrid>
      </Field>

      <Field>
        <LabelRow>
          <Label htmlFor="quote">인상 깊은 한 줄</Label>
          <AiButton
            type="button"
            onClick={handleSuggest}
            disabled={!canSuggest}
            $loading={suggesting}
            aria-busy={suggesting}
            aria-describedby={bookTitle && form.tagLabel ? undefined : 'ai-hint'}
          >
            {suggesting ? (
              <>
                <Spinner size={14} strokeWidth={2.4} aria-hidden />
                작성 중…
              </>
            ) : (
              <>
                <Sparkles size={14} strokeWidth={2.2} aria-hidden />
                AI 작성
              </>
            )}
          </AiButton>
        </LabelRow>
        <Textarea
          ref={quoteRef}
          id="quote"
          value={form.quote}
          onChange={(e) => set({ quote: e.target.value })}
          placeholder="마음에 남은 한 문장을 옮겨 적거나, AI 작성으로 시작해 보세요"
          maxLength={QUOTE_MAX}
          rows={5}
          readOnly={suggesting}
        />
        <FieldFoot>
          <AiHint id="ai-hint">
            {bookTitle && form.tagLabel ? 'AI가 쓴 문장은 공유하기 전에 자유롭게 고칠 수 있어요' : '책과 상황을 고르면 AI 작성을 쓸 수 있어요'}
          </AiHint>
          <Counter $full={form.quote.length >= QUOTE_MAX}>
            {form.quote.length}/{QUOTE_MAX}
          </Counter>
        </FieldFoot>
      </Field>

      <PublicNote>
        <Globe size={14} strokeWidth={2.2} aria-hidden />
        커뮤니티 피드에 공개돼요. 내 책장에는 추가되지 않아요.
      </PublicNote>

      <ConfirmDialog
        open={confirmOverwrite}
        title="AI 문장으로 바꿀까요?"
        message="지금 적어 둔 문장은 지워지고 AI가 쓴 문장으로 바뀌어요."
        confirmLabel="바꾸기"
        tone="accent"
        onConfirm={requestSuggestion}
        onCancel={() => setConfirmOverwrite(false)}
      />
      {toast && <Toast key={toast.key} message={toast.message} />}
    </FormScreen>
  );
}

const hiddenRadio = `
  input {
    position: absolute;
    opacity: 0;
    pointer-events: none;
  }
`;

const TagGrid = styled.div`
  display: flex;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.space(2)};
  margin-top: ${({ theme }) => theme.space(1)};
`;

const TagOption = styled.label`
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 14px;
  border: 1px solid ${({ $selected, theme }) => ($selected ? theme.colors.accent : theme.colors.border)};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: 14px;
  font-weight: 600;
  color: ${({ $selected, theme }) => ($selected ? theme.colors.accent : theme.colors.textSecondary)};
  background: ${({ $selected, theme }) => ($selected ? theme.colors.accentSoft : theme.colors.surface)};
  cursor: pointer;
  user-select: none;
  transition:
    background ${({ theme }) => theme.motion.fast},
    border-color ${({ theme }) => theme.motion.fast},
    transform ${({ theme }) => theme.motion.fast};

  &:active {
    transform: scale(0.95);
  }

  ${hiddenRadio}

  &:has(input:focus-visible) {
    outline: 2px solid ${({ theme }) => theme.colors.accent};
    outline-offset: 2px;
  }
`;

const spin = keyframes`
  to { transform: rotate(360deg); }
`;

const Spinner = styled(Loader2)`
  animation: ${spin} 0.8s linear infinite;

  @media (prefers-reduced-motion: reduce) {
    animation: none;
  }
`;

/* 'AI 작성' — 라벨 오른쪽의 작은 알약 버튼 */
const AiButton = styled.button`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.space(1)};
  height: 32px;
  padding: 0 ${({ theme }) => theme.space(3)};
  border: 1px solid ${({ theme }) => theme.colors.accent};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
  background: ${({ theme }) => theme.colors.accentSoft};
  cursor: pointer;
  transition:
    background ${({ theme }) => theme.motion.fast},
    transform ${({ theme }) => theme.motion.fast};

  &:active:not(:disabled) {
    transform: scale(0.95);
  }

  &:focus-visible {
    outline: 2px solid ${({ theme }) => theme.colors.accent};
    outline-offset: 2px;
  }

  /* 작성 중에는 그대로 진하게 보이고, 조건이 안 맞을 때만 흐리게 */
  &:disabled {
    cursor: ${({ $loading }) => ($loading ? 'progress' : 'not-allowed')};
    border-color: ${({ $loading, theme }) => ($loading ? theme.colors.accent : theme.colors.border)};
    color: ${({ $loading, theme }) => ($loading ? theme.colors.accent : theme.colors.textTertiary)};
    background: ${({ $loading, theme }) => ($loading ? theme.colors.accentSoft : theme.colors.surfaceMuted)};
  }
`;

const FieldFoot = styled.div`
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: ${({ theme }) => theme.space(2)};
`;

const AiHint = styled.p`
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textTertiary};
  word-break: keep-all;
`;

const PublicNote = styled.p`
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;
