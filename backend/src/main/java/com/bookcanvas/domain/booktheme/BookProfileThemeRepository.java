package com.bookcanvas.domain.booktheme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookProfileThemeRepository extends JpaRepository<BookProfileTheme, Long> {

    Optional<BookProfileTheme> findByBookKey(String bookKey);

    List<BookProfileTheme> findByBookKeyIn(Collection<String> bookKeys);

    /** 아직 기본 테마인 것 중 AI 재시도 횟수가 가장 적은 하나 (백그라운드 재시도용) */
    Optional<BookProfileTheme> findFirstByAiGeneratedFalseAndAiAttemptsLessThanOrderByAiAttemptsAscIdAsc(int maxAttempts);
}
