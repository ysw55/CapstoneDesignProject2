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

    /** AI 테마는 됐지만 배너 그림이 아직 없는 것 하나 (그림 모델을 쓸 수 있을 때) */
    Optional<BookProfileTheme> findFirstByAiGeneratedTrueAndBannerImageAtIsNullAndImageAttemptsLessThanOrderByIdAsc(int maxAttempts);
}
