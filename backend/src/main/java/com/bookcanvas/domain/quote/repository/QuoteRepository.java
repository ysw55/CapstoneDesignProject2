package com.bookcanvas.domain.quote.repository;

import com.bookcanvas.domain.quote.entity.Quote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Quote 레포지토리
 *
 * <p>작성자(User)·도서(Book)는 N:1 이라 fetch join 해도 페이징(LIMIT)이 정상 동작합니다.
 * 태그 컬렉션은 fetch join 하지 않고 Quote 의 {@code @BatchSize} 로 IN 쿼리 일괄 로딩합니다.
 * (컬렉션 fetch join + 페이징은 HHH90003004 경고와 함께 전체를 메모리로 읽어 옴)
 */
public interface QuoteRepository extends JpaRepository<Quote, Long> {

    /** 전체 공개 피드 (최신순은 Pageable 로 전달). viewerId 가 차단한 작성자의 글과 신고한 글은 뺀다 */
    @Query(value = """
            SELECT q FROM Quote q
            JOIN FETCH q.user
            JOIN FETCH q.book
            WHERE q.isPublic = true
              AND NOT EXISTS (SELECT ub.id FROM UserBlock ub WHERE ub.blocker.id = :viewerId AND ub.blocked = q.user)
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """,
            countQuery = """
            SELECT COUNT(q) FROM Quote q
            WHERE q.isPublic = true
              AND NOT EXISTS (SELECT ub.id FROM UserBlock ub WHERE ub.blocker.id = :viewerId AND ub.blocked = q.user)
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """)
    Page<Quote> findPublicFeed(@Param("viewerId") Long viewerId, Pageable pageable);

    /** 한 사람이 쓴 공개 글 (상대 프로필 '남긴 글'). viewerId 가 신고한 글은 뺀다. 정렬은 Pageable 로 전달 */
    @Query(value = """
            SELECT q FROM Quote q
            JOIN FETCH q.user
            JOIN FETCH q.book
            WHERE q.user.id = :authorId AND q.isPublic = true
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """,
            countQuery = """
            SELECT COUNT(q) FROM Quote q
            WHERE q.user.id = :authorId AND q.isPublic = true
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """)
    Page<Quote> findPublicByAuthor(@Param("authorId") Long authorId, @Param("viewerId") Long viewerId, Pageable pageable);

    /** 한 사람이 쓴 공개 글 수 */
    @Query("SELECT COUNT(q) FROM Quote q WHERE q.user.id = :authorId AND q.isPublic = true")
    long countPublicByAuthor(@Param("authorId") Long authorId);

    /** 내가 쓴 글 (공개 여부와 상관없이 모두). 정렬은 Pageable 로 전달 */
    @Query(value = """
            SELECT q FROM Quote q
            JOIN FETCH q.user
            JOIN FETCH q.book
            WHERE q.user.id = :userId
            """,
            countQuery = "SELECT COUNT(q) FROM Quote q WHERE q.user.id = :userId")
    Page<Quote> findMine(@Param("userId") Long userId, Pageable pageable);

    /**
     * 주어진 태그 ID 중 하나 이상 포함된 공개 Quote (OR 조건)
     *
     * <p>한 Quote 에 여러 태그가 붙으면 JOIN 결과가 중복될 수 있으므로 서브쿼리로 필터링합니다.
     */
    @Query(value = """
            SELECT q FROM Quote q
            JOIN FETCH q.user
            JOIN FETCH q.book
            WHERE q.isPublic = true
              AND q.id IN (SELECT qtm.quote.id FROM QuoteTagMap qtm WHERE qtm.tag.id IN :tagIds)
              AND NOT EXISTS (SELECT ub.id FROM UserBlock ub WHERE ub.blocker.id = :viewerId AND ub.blocked = q.user)
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """,
            countQuery = """
            SELECT COUNT(q) FROM Quote q
            WHERE q.isPublic = true
              AND q.id IN (SELECT qtm.quote.id FROM QuoteTagMap qtm WHERE qtm.tag.id IN :tagIds)
              AND NOT EXISTS (SELECT ub.id FROM UserBlock ub WHERE ub.blocker.id = :viewerId AND ub.blocked = q.user)
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """)
    Page<Quote> findByTagIds(@Param("viewerId") Long viewerId, @Param("tagIds") List<Long> tagIds, Pageable pageable);

    /**
     * 커뮤니티 검색 — 책 제목 · 저자 · 작성자 닉네임 중 하나({@code field})에 {@code pattern} 이 들어간 공개 글.
     *
     * <p>{@code pattern} 은 이미 소문자 + {@code %…%} 로 감싸고 {@code %, _, !} 를 {@code !} 로 이스케이프한 값이에요.
     * (MySQL 문자열에서 역슬래시가 특수 문자라 이스케이프 문자로 {@code !} 를 써요)
     * 태그를 고르지 않았으면 {@code allTags = true} 로 태그 조건을 건너뛰어요. 차단·신고 규칙은 피드와 같아요.
     */
    @Query(value = """
            SELECT q FROM Quote q
            JOIN FETCH q.user u
            JOIN FETCH q.book b
            WHERE q.isPublic = true
              AND ((:field = 'BOOK_TITLE' AND LOWER(b.title) LIKE :pattern ESCAPE '!')
                OR (:field = 'AUTHOR' AND LOWER(b.author) LIKE :pattern ESCAPE '!')
                OR (:field = 'USER' AND LOWER(u.username) LIKE :pattern ESCAPE '!'))
              AND (:allTags = true OR q.id IN (SELECT qtm.quote.id FROM QuoteTagMap qtm WHERE qtm.tag.id IN :tagIds))
              AND NOT EXISTS (SELECT ub.id FROM UserBlock ub WHERE ub.blocker.id = :viewerId AND ub.blocked = q.user)
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """,
            countQuery = """
            SELECT COUNT(q) FROM Quote q
            JOIN q.user u
            JOIN q.book b
            WHERE q.isPublic = true
              AND ((:field = 'BOOK_TITLE' AND LOWER(b.title) LIKE :pattern ESCAPE '!')
                OR (:field = 'AUTHOR' AND LOWER(b.author) LIKE :pattern ESCAPE '!')
                OR (:field = 'USER' AND LOWER(u.username) LIKE :pattern ESCAPE '!'))
              AND (:allTags = true OR q.id IN (SELECT qtm.quote.id FROM QuoteTagMap qtm WHERE qtm.tag.id IN :tagIds))
              AND NOT EXISTS (SELECT ub.id FROM UserBlock ub WHERE ub.blocker.id = :viewerId AND ub.blocked = q.user)
              AND NOT EXISTS (SELECT qr.id FROM QuoteReport qr WHERE qr.reporter.id = :viewerId AND qr.quote = q)
            """)
    Page<Quote> search(@Param("viewerId") Long viewerId,
                       @Param("field") String field,
                       @Param("pattern") String pattern,
                       @Param("allTags") boolean allTags,
                       @Param("tagIds") List<Long> tagIds,
                       Pageable pageable);
}
