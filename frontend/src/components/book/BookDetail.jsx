import React from 'react';
import styled from 'styled-components';
import { BadgeCheck, ExternalLink } from 'lucide-react';
import BookCover from './BookCover';
import { formatDate } from '../../utils/format';

/**
 * 책 정보 (읽기 전용) — 표지 · 제목 · 저자 · 완독 날짜 · 완독 인증 · 예스24 링크.
 * 내 책장의 책 정보 시트와 다른 사람 책장의 책 정보 시트가 함께 써요.
 * 예스24 이용 조건: 책 정보를 보여 줄 때 출처 표기와 상품 링크를 함께 둬요.
 */
export default function BookDetail({ book }) {
  return (
    <Detail>
      <DetailCover>
        <BookCover title={book.title} author={book.author} color={book.coverColor} imageUrl={book.coverImageUrl} size="lg" />
      </DetailCover>
      <DetailInfo>
        <DetailTitle>{book.title}</DetailTitle>
        <DetailAuthor>{book.author}</DetailAuthor>
        <DetailRows>
          <dt>완독 날짜</dt>
          <dd>{formatDate(book.completedAt)}</dd>
          <dt>완독 인증</dt>
          <dd>
            {book.certified ? (
              <DetailCertified>
                <BadgeCheck size={14} strokeWidth={2.4} aria-hidden /> 인증 완료
              </DetailCertified>
            ) : (
              '아직 인증 전'
            )}
          </dd>
        </DetailRows>
        {book.productUrl && (
          <DetailSource>
            <a href={book.productUrl} target="_blank" rel="noopener noreferrer">
              예스24에서 보기 <ExternalLink size={12} strokeWidth={2.2} aria-hidden />
            </a>
            <span>도서 정보 제공: 예스24</span>
          </DetailSource>
        )}
      </DetailInfo>
    </Detail>
  );
}

const Detail = styled.div`
  display: flex;
  gap: ${({ theme }) => theme.space(4)};
  align-items: flex-start;
`;

const DetailCover = styled.div`
  flex-shrink: 0;
`;

const DetailInfo = styled.div`
  min-width: 0;
  flex: 1;
`;

const DetailTitle = styled.h3`
  font-family: ${({ theme }) => theme.font.serif};
  font-size: ${({ theme }) => theme.fontSize.lg};
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.02em;
  word-break: keep-all;
`;

const DetailAuthor = styled.p`
  margin-top: 2px;
  font-size: ${({ theme }) => theme.fontSize.sm};
  color: ${({ theme }) => theme.colors.textSecondary};
`;

const DetailSource = styled.div`
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: ${({ theme }) => theme.space(3)};
  font-size: 12px;

  a {
    display: inline-flex;
    align-items: center;
    gap: 3px;
    font-weight: 700;
    color: ${({ theme }) => theme.colors.accent};
  }

  span {
    color: ${({ theme }) => theme.colors.textTertiary};
  }
`;

const DetailRows = styled.dl`
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 6px ${({ theme }) => theme.space(3)};
  margin-top: ${({ theme }) => theme.space(4)};
  font-size: ${({ theme }) => theme.fontSize.sm};

  dt {
    color: ${({ theme }) => theme.colors.textTertiary};
  }

  dd {
    font-weight: 600;
    font-variant-numeric: tabular-nums;
  }
`;

const DetailCertified = styled.span`
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: ${({ theme }) => theme.colors.accent};
`;
