package com.bookcanvas.domain.ranking;

import com.bookcanvas.domain.quote.entity.Quote;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 랭킹 집계 쿼리 모음
 *
 * <p>책장(BookCompletion)과 커뮤니티(QuoteLike) 두 도메인을 함께 집계하므로 각 엔티티 레포지토리가 아니라 여기에 둔다.
 * 순위 쿼리는 GROUP BY + ORDER BY + LIMIT 한 번으로 상위 N권만 가져오고,
 * 화면에 보조로 보여 줄 숫자(독자 수 · 좋아요 수 · 대표 문장)는 그 N권에 대해서만 IN 쿼리로 채운다.
 * 동점이면 먼저 등록된 책(book_id 가 작은 책)이 앞에 온다.
 */
@Repository
@RequiredArgsConstructor
public class RankingQueryRepository {

    private final EntityManager em;

    /** [bookId, 독자 수] — 전체 기간 */
    public List<Object[]> topBooksByReaders(int limit) {
        return em.createQuery("""
                        SELECT c.book.id, COUNT(c) FROM BookCompletion c
                        GROUP BY c.book.id
                        ORDER BY COUNT(c) DESC, c.book.id ASC
                        """, Object[].class)
                .setMaxResults(limit)
                .getResultList();
    }

    /** [bookId, 독자 수] — 완독 날짜가 [from, to] 안인 기록만 */
    public List<Object[]> topBooksByReadersBetween(LocalDate from, LocalDate to, int limit) {
        return em.createQuery("""
                        SELECT c.book.id, COUNT(c) FROM BookCompletion c
                        WHERE c.completedAt BETWEEN :from AND :to
                        GROUP BY c.book.id
                        ORDER BY COUNT(c) DESC, c.book.id ASC
                        """, Object[].class)
                .setParameter("from", from)
                .setParameter("to", to)
                .setMaxResults(limit)
                .getResultList();
    }

    /** [bookId, 좋아요 합계] — 공개 글이 받은 좋아요만 */
    public List<Object[]> topBooksByLikes(int limit) {
        return em.createQuery("""
                        SELECT q.book.id, COUNT(l) FROM QuoteLike l JOIN l.quote q
                        WHERE q.isPublic = true
                        GROUP BY q.book.id
                        ORDER BY COUNT(l) DESC, q.book.id ASC
                        """, Object[].class)
                .setMaxResults(limit)
                .getResultList();
    }

    /** 책별 전체 독자 수 */
    public Map<Long, Long> readerCounts(Collection<Long> bookIds) {
        return toMap(em.createQuery("""
                        SELECT c.book.id, COUNT(c) FROM BookCompletion c
                        WHERE c.book.id IN :ids
                        GROUP BY c.book.id
                        """, Object[].class)
                .setParameter("ids", bookIds)
                .getResultList());
    }

    /** 책별 좋아요 합계 */
    public Map<Long, Long> likeCounts(Collection<Long> bookIds) {
        return toMap(em.createQuery("""
                        SELECT q.book.id, COUNT(l) FROM QuoteLike l JOIN l.quote q
                        WHERE q.isPublic = true AND q.book.id IN :ids
                        GROUP BY q.book.id
                        """, Object[].class)
                .setParameter("ids", bookIds)
                .getResultList());
    }

    /** [quoteId, bookId, 좋아요 수] — 주어진 책들의 공개 글 전부 (좋아요 0개인 글 포함) */
    public List<Object[]> quoteLikeCounts(Collection<Long> bookIds) {
        return em.createQuery("""
                        SELECT q.id, q.book.id, COUNT(l) FROM Quote q
                        LEFT JOIN QuoteLike l ON l.quote = q
                        WHERE q.isPublic = true AND q.book.id IN :ids
                        GROUP BY q.id, q.book.id
                        """, Object[].class)
                .setParameter("ids", bookIds)
                .getResultList();
    }

    /** 대표 문장 표시용 — 작성자까지 한 번에 */
    public List<Quote> findQuotesWithUser(Collection<Long> quoteIds) {
        return em.createQuery("SELECT q FROM Quote q JOIN FETCH q.user WHERE q.id IN :ids", Quote.class)
                .setParameter("ids", quoteIds)
                .getResultList();
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));
    }
}
