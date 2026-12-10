package com.bookcanvas.domain.booktheme;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookProfileThemeRepository extends JpaRepository<BookProfileTheme, Long> {

    Optional<BookProfileTheme> findByBookKey(String bookKey);

    List<BookProfileTheme> findByBookKeyIn(Collection<String> bookKeys);

    /**
     * 아직 기본 테마인 것 중 AI 재시도 횟수가 가장 적은 것 (백그라운드 재시도용).
     * 상점에서 누군가 산 책만 — 아무도 사지 않은 책에는 AI 호출을 쓰지 않는다.
     */
    @Query("""
            select t from BookProfileTheme t
            where t.aiGenerated = false and t.aiAttempts < :maxAttempts
              and exists (select p.id from BookThemePurchase p where p.bookKey = t.bookKey)
            order by t.aiAttempts asc, t.id asc
            """)
    List<BookProfileTheme> findPurchasedNeedingAi(@Param("maxAttempts") int maxAttempts, Pageable pageable);

    /** 아직 기본 테마인 것 전부 중 하나 — 아무도 사지 않은 책도 미리 만들어 둘 때 (app.book-theme.upgrade-unpurchased) */
    @Query("""
            select t from BookProfileTheme t
            where t.aiGenerated = false and t.aiAttempts < :maxAttempts
            order by t.aiAttempts asc, t.id asc
            """)
    List<BookProfileTheme> findAnyNeedingAi(@Param("maxAttempts") int maxAttempts, Pageable pageable);

    /** AI 테마는 됐지만 배너 그림이 아직 없는 것 (그림 모델을 쓸 수 있을 때). 역시 산 책만 */
    @Query("""
            select t from BookProfileTheme t
            where t.aiGenerated = true and t.bannerImageAt is null and t.imageAttempts < :maxAttempts
              and exists (select p.id from BookThemePurchase p where p.bookKey = t.bookKey)
            order by t.id asc
            """)
    List<BookProfileTheme> findPurchasedNeedingImage(@Param("maxAttempts") int maxAttempts, Pageable pageable);
}
