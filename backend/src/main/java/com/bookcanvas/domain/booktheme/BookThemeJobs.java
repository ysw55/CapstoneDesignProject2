package com.bookcanvas.domain.booktheme;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 책 완독 테마 백그라운드 작업.
 *
 * <ul>
 *   <li><b>시작 시 채우기</b> ({@link Backfill}): 상점 개편 전에 쓰던 테마를 구매 기록으로 옮기고(한 번만),
 *       산 책 중 테마가 없는 책에 기본 테마를 만든다. 시드(@Order 2 · 3) 다음에 실행.</li>
 *   <li><b>AI 로 바꾸기</b> ({@link Upgrader}): 일정 간격으로 누군가 산 책의 기본 테마 하나씩 AI 테마로 바꿔 본다.
 *       Gemini 무료 호출 한도를 넘지 않도록 천천히(기본 10초에 하나). 테스트에서는 꺼 둔다.</li>
 * </ul>
 */
public final class BookThemeJobs {

    private BookThemeJobs() {
    }

    @Slf4j
    @Component
    @Order(4)
    @RequiredArgsConstructor
    public static class Backfill implements ApplicationRunner {

        private final BookThemeService bookThemeService;

        @Override
        public void run(ApplicationArguments args) {
            try {
                int granted = bookThemeService.grantLegacyPurchases();
                if (granted > 0) log.info("[BookTheme] 상점 개편 전에 갖고 있던 책 테마 {}개를 구매 기록으로 옮겼어요", granted);
                int created = bookThemeService.backfillFallbackThemes();
                if (created > 0) log.info("[BookTheme] 완독한 책 {}권에 기본 테마를 채웠어요 (AI 테마로 차례대로 바뀌어요)", created);
            } catch (Exception e) {
                log.warn("[BookTheme] 기본 테마 채우기 실패: {}", e.getMessage());
            }
        }
    }

    @Slf4j
    @Component
    @RequiredArgsConstructor
    @ConditionalOnProperty(prefix = "app.book-theme", name = "upgrade-enabled", havingValue = "true", matchIfMissing = true)
    public static class Upgrader {

        private final BookThemeService bookThemeService;

        @Scheduled(initialDelayString = "${app.book-theme.upgrade-initial-delay-ms:20000}",
                fixedDelayString = "${app.book-theme.upgrade-delay-ms:10000}")
        public void upgradeOne() {
            try {
                bookThemeService.upgradeOne();
            } catch (Exception e) {
                log.warn("[BookTheme] AI 테마 바꾸기 실패: {}", e.getMessage());
            }
        }
    }
}
