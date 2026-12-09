import React, { useCallback, useEffect, useState } from 'react';
import styled, { css } from 'styled-components';
import { Bookmark, BellOff, Heart, MessageCircle, RefreshCw, Sparkles } from 'lucide-react';
import { BottomSheet } from '../common/Modal';
import { fetchNotifications, markAllNotificationsRead, markNotificationRead } from '../../api/notifications';
import { relativeTime } from '../../utils/format';

/** 알림 종류별 아이콘 · 뱃지 */
const KIND = {
  SYSTEM: { icon: Sparkles, badge: '업데이트' },
  LIKE: { icon: Heart, badge: null },
  BOOKMARK: { icon: Bookmark, badge: null },
  COMMENT: { icon: MessageCircle, badge: null },
};

/**
 * 커뮤니티 우측 상단 알림 버튼으로 여는 알림 목록 시트.
 * onOpenNotification(notification): 알림을 누르면 (읽음 처리 뒤) 부른다 — 글로 이동은 부르는 쪽에서.
 * onUnreadChange(count): 읽음 처리로 읽지 않은 수가 바뀌면 알려 준다.
 */
export default function NotificationSheet({ open, onClose, onOpenNotification, onUnreadChange }) {
  const [items, setItems] = useState(null); // null = 불러오는 중
  const [error, setError] = useState(false);

  const load = useCallback(() => {
    setError(false);
    fetchNotifications()
      .then((list) => {
        setItems(list);
        onUnreadChange?.(list.filter((n) => !n.read).length);
      })
      .catch(() => {
        setItems([]);
        setError(true);
      });
  }, [onUnreadChange]);

  useEffect(() => {
    if (open) {
      setItems(null);
      load();
    }
  }, [open, load]);

  const unreadCount = items?.filter((n) => !n.read).length ?? 0;

  const handleReadAll = () => {
    if (!unreadCount) return;
    setItems((prev) => prev.map((n) => ({ ...n, read: true })));
    onUnreadChange?.(0);
    markAllNotificationsRead().catch(load); // 실패하면 서버 상태로 다시
  };

  const handleClick = (n) => {
    if (!n.read) {
      const next = items.map((x) => (x.notificationId === n.notificationId ? { ...x, read: true } : x));
      setItems(next);
      onUnreadChange?.(next.filter((x) => !x.read).length);
      markNotificationRead(n.notificationId).catch(() => {});
    }
    onOpenNotification?.(n);
  };

  return (
    <BottomSheet
      open={open}
      onClose={onClose}
      title="알림"
      headerAction={
        <ReadAllButton type="button" onClick={handleReadAll} disabled={!unreadCount}>
          모두 읽음
        </ReadAllButton>
      }
    >
      {items === null ? (
        <Message aria-busy="true">알림을 불러오고 있어요…</Message>
      ) : error ? (
        <Message>
          알림을 불러오지 못했어요.
          <RetryButton type="button" onClick={load}>
            <RefreshCw size={14} strokeWidth={2.2} aria-hidden /> 다시 시도
          </RetryButton>
        </Message>
      ) : items.length === 0 ? (
        <Empty>
          <BellOff size={28} strokeWidth={1.6} aria-hidden />
          아직 도착한 알림이 없어요.
        </Empty>
      ) : (
        <List>
          {items.map((n) => {
            const kind = KIND[n.type] ?? KIND.SYSTEM;
            const Icon = kind.icon;
            return (
              <li key={n.notificationId}>
                <Item type="button" $unread={!n.read} onClick={() => handleClick(n)}>
                  <IconBubble $type={n.type} aria-hidden>
                    <Icon size={18} strokeWidth={2} />
                  </IconBubble>
                  <Body>
                    <Text>
                      {kind.badge && <Badge>[{kind.badge}]</Badge>} {n.type === 'SYSTEM' && <strong>{n.title} · </strong>}
                      {n.message}
                    </Text>
                    <Time dateTime={n.createdAt}>{relativeTime(n.createdAt)}</Time>
                  </Body>
                  {!n.read && <UnreadDot aria-label="읽지 않음" />}
                </Item>
              </li>
            );
          })}
        </List>
      )}
    </BottomSheet>
  );
}

const ReadAllButton = styled.button`
  height: 32px;
  padding: 0 ${({ theme }) => theme.space(3)};
  border-radius: ${({ theme }) => theme.radius.pill};
  font-size: ${({ theme }) => theme.fontSize.sm};
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
  background: ${({ theme }) => theme.colors.accentSoft};

  &:disabled {
    color: ${({ theme }) => theme.colors.textTertiary};
    background: ${({ theme }) => theme.colors.surfaceMuted};
  }
`;

const List = styled.ul`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.space(1)};
  margin: 0 -${({ theme }) => theme.space(2)};
`;

const Item = styled.button`
  display: flex;
  align-items: flex-start;
  gap: ${({ theme }) => theme.space(3)};
  width: 100%;
  padding: ${({ theme }) => theme.space(3)};
  border-radius: ${({ theme }) => theme.radius.md};
  text-align: left;
  background: ${({ $unread, theme }) => ($unread ? theme.colors.accentSoft : 'transparent')};
  transition: background ${({ theme }) => theme.motion.fast};

  &:active {
    background: ${({ theme }) => theme.colors.surfaceMuted};
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
`;

const iconTone = {
  LIKE: css`
    color: ${({ theme }) => theme.colors.danger};
    background: ${({ theme }) => theme.colors.dangerSoft};
  `,
  SYSTEM: css`
    color: ${({ theme }) => theme.colors.onAccent};
    background: ${({ theme }) => theme.colors.accent};
  `,
};

const IconBubble = styled.span`
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  color: ${({ theme }) => theme.colors.accent};
  background: ${({ theme }) => theme.colors.surfaceMuted};
  ${({ $type }) => iconTone[$type]}
`;

const Body = styled.span`
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
`;

const Text = styled.span`
  font-size: ${({ theme }) => theme.fontSize.sm};
  line-height: 1.5;
  color: ${({ theme }) => theme.colors.textPrimary};
  word-break: keep-all;
  overflow-wrap: anywhere;

  strong {
    font-weight: 700;
  }
`;

const Badge = styled.span`
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
`;

const Time = styled.time`
  font-size: 12px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;

const UnreadDot = styled.span`
  flex-shrink: 0;
  width: 8px;
  height: 8px;
  margin-top: 6px;
  border-radius: 50%;
  background: ${({ theme }) => theme.colors.accent};
`;

const Message = styled.p`
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: ${({ theme }) => theme.space(2)};
  padding: ${({ theme }) => theme.space(10)} 0;
  font-size: 14px;
  text-align: center;
  color: ${({ theme }) => theme.colors.textSecondary};
`;

const RetryButton = styled.button`
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  font-weight: 700;
  color: ${({ theme }) => theme.colors.accent};
`;

const Empty = styled.div`
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: ${({ theme }) => theme.space(3)};
  padding: ${({ theme }) => theme.space(12)} 0;
  font-size: 14px;
  color: ${({ theme }) => theme.colors.textTertiary};
`;
