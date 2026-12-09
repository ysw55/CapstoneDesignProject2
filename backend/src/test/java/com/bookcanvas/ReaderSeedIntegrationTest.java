package com.bookcanvas;

import com.bookcanvas.domain.book.entity.BookCompletion;
import com.bookcanvas.domain.book.repository.BookCompletionRepository;
import com.bookcanvas.domain.booktheme.BookProfileThemeRepository;
import com.bookcanvas.domain.quote.repository.QuoteCommentRepository;
import com.bookcanvas.domain.quote.repository.QuoteLikeRepository;
import com.bookcanvas.domain.quote.repository.QuoteRepository;
import com.bookcanvas.domain.shop.ShopItem;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import com.bookcanvas.global.demo.ReaderSeedInitializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 실제 회원형 시드 10명 정합성 (H2).
 * 시드 데이터가 다른 테스트의 DB 에 섞이지 않도록 이 테스트만 쓰는 별도 인메모리 DB 를 쓴다.
 */
@SpringBootTest(properties = {
        "app.demo.seed-enabled=true",
        "app.book-search.yes24-api-key=",
        "spring.datasource.url=jdbc:h2:mem:readerseed;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        // application.yml 이 MySQL 방언으로 고정돼 있어, 기존 시연 시드의 LIKE 쿼리(escape '\\')를 H2 가 거부한다
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReaderSeedIntegrationTest {

    /** README '시연 계정' 표와 같은 목록 — 바뀌면 README 도 함께 고칠 것 */
    private static final Map<String, String> ACCOUNTS = Map.of(
            "minseo.book@example.com", "책읽는민서",
            "jihoon.read@example.com", "지훈의서재",
            "seoyeon.dawn@example.com", "새벽세시독서",
            "dohyun.commute@example.com", "퇴근길한권",
            "yerin.underline@example.com", "밑줄긋는여름",
            "haneul.quotes@example.com", "문장수집가하늘",
            "junho.sf@example.com", "SF덕후준호",
            "sujin.slow@example.com", "느리게읽는사람",
            "hyejin.cat@example.com", "책방고양이",
            "taeyang.page@example.com", "오늘의페이지");
    private static final String PASSWORD = "Test1234!";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired BookCompletionRepository bookCompletionRepository;
    @Autowired QuoteRepository quoteRepository;
    @Autowired QuoteLikeRepository quoteLikeRepository;
    @Autowired QuoteCommentRepository quoteCommentRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ReaderSeedInitializer readerSeedInitializer;
    @Autowired BookProfileThemeRepository bookProfileThemeRepository;

    private List<BookCompletion> shelfOf(User user) {
        return bookCompletionRepository.findAll().stream()
                .filter(c -> c.getUser().getId().equals(user.getId()))
                .toList();
    }

    @Test
    @DisplayName("10명 모두 이메일 + 공통 비밀번호로 로그인되고, 비밀번호는 BCrypt 로 저장된다")
    void login() throws Exception {
        for (Map.Entry<String, String> account : ACCOUNTS.entrySet()) {
            User user = userRepository.findByEmail(account.getKey()).orElseThrow();
            assertThat(user.getUsername()).isEqualTo(account.getValue());
            assertThat(user.getPassword()).isNotEqualTo(PASSWORD).startsWith("$2");
            assertThat(passwordEncoder.matches(PASSWORD, user.getPassword())).isTrue();

            String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", account.getKey(), "password", PASSWORD))))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            String token = objectMapper.readTree(body).get("accessToken").asText();

            JsonNode me = objectMapper.readTree(mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertThat(me.get("username").asText()).isEqualTo(account.getValue());
        }
    }

    @Test
    @DisplayName("책장 5~10권, 완독 인증 2~3권(독후감 200자 이상 · 100P), 포인트 = 인증 보상 - 상점 구매, 프로필 스킨 적용")
    void shelvesAndCertifications() {
        for (String email : ACCOUNTS.keySet()) {
            User user = userRepository.findByEmail(email).orElseThrow();
            List<BookCompletion> shelf = shelfOf(user);
            List<BookCompletion> certified = shelf.stream().filter(BookCompletion::isCertified).toList();

            assertThat(shelf).as(email + " 책장 권수").hasSizeBetween(5, 10);
            assertThat(certified).as(email + " 인증 권수").hasSizeBetween(2, 3);
            assertThat(shelf).allSatisfy(c -> {
                assertThat(c.getShelf()).as("책장에 꽂혀 있음").isNotNull();
                assertThat(c.isArchived()).isFalse();
            });
            assertThat(certified).allSatisfy(c -> {
                assertThat(c.getReviewText().trim()).as(email + " 독후감").hasSizeGreaterThanOrEqualTo(200);
                assertThat(c.getEarnedPoint()).isEqualTo(100);
            });

            int spent = user.getOwnedItemList().stream().mapToInt(code -> ShopItem.fromCode(code).orElseThrow().price()).sum();
            assertThat(user.getRewardPoint()).as(email + " 포인트").isEqualTo(100 * certified.size() - spent);
            // 꾸미지 않은 사람도 완독 인증 보상으로 기본 스킨을 받는다
            assertThat(user.getProfileBorderColor()).isNotNull();
            if (user.getProfileFrame() != null) {
                assertThat(user.owns(user.getProfileFrame())).as("산 테두리만 달 수 있음").isTrue();
            }
        }
        // 일부는 배경색 · 테두리로 꾸몄다
        List<User> readers = ACCOUNTS.keySet().stream().map(e -> userRepository.findByEmail(e).orElseThrow()).toList();
        assertThat(readers.stream().filter(u -> u.getProfileFrame() != null).count()).isBetween(3L, 9L);
    }

    @Test
    @DisplayName("완독 날짜는 이번 달 ~ 4달 전에 퍼져 있고, 이번 달 · 인기 책이 여러 계정에 겹친다 (랭킹용)")
    void dates() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        LocalDate oldest = YearMonth.from(today).minusMonths(4).atDay(1);
        List<BookCompletion> all = ACCOUNTS.keySet().stream()
                .flatMap(e -> shelfOf(userRepository.findByEmail(e).orElseThrow()).stream())
                .toList();

        assertThat(all).allSatisfy(c -> assertThat(c.getCompletedAt()).isBetween(oldest, today));
        Map<YearMonth, Long> byMonth = all.stream()
                .collect(Collectors.groupingBy(c -> YearMonth.from(c.getCompletedAt()), Collectors.counting()));
        assertThat(byMonth).hasSize(5);
        assertThat(byMonth.get(YearMonth.from(today))).isGreaterThanOrEqualTo(15);

        Map<String, Long> readersPerBook = all.stream()
                .collect(Collectors.groupingBy(c -> c.getBook().getTitle(), Collectors.counting()));
        assertThat(readersPerBook.get("데미안")).isGreaterThanOrEqualTo(5);
        assertThat(readersPerBook.values().stream().filter(n -> n >= 3).count()).isGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("시드 회원도 완독 인증한 책마다 책 완독 테마가 열려 있고, 같은 책은 테마 하나를 함께 쓴다")
    void bookThemes() throws Exception {
        for (String email : ACCOUNTS.keySet()) {
            User user = userRepository.findByEmail(email).orElseThrow();
            long certified = shelfOf(user).stream().filter(BookCompletion::isCertified).count();

            String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            String token = objectMapper.readTree(body).get("accessToken").asText();
            JsonNode themes = objectMapper.readTree(mockMvc.perform(get("/api/books/completions/themes")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertThat(themes).as(email + " 테마 수").hasSize((int) certified);
            themes.forEach(t -> assertThat(t.at("/spec/background/colors").size()).isGreaterThanOrEqualTo(2));
        }
        // 책 하나당 테마 하나: 데미안을 인증한 사람이 여럿이어도 테마 행은 하나
        long demianThemes = bookProfileThemeRepository.findAll().stream()
                .filter(t -> t.getBookTitle().equals("데미안")).count();
        assertThat(demianThemes).isEqualTo(1);
        assertThat(bookProfileThemeRepository.findAll()).extracting(t -> t.getBookKey()).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("계정마다 글 2개, 다른 시드 회원의 좋아요 · 댓글이 달려 있다")
    void posts() {
        Map<Long, User> readers = ACCOUNTS.keySet().stream()
                .map(e -> userRepository.findByEmail(e).orElseThrow())
                .collect(Collectors.toMap(User::getId, Function.identity()));
        var quotes = quoteRepository.findAll().stream().filter(q -> readers.containsKey(q.getUser().getId())).toList();
        assertThat(quotes).hasSize(20);

        var likes = quoteLikeRepository.findAll().stream()
                .filter(l -> readers.containsKey(l.getQuote().getUser().getId()))
                .toList();
        assertThat(likes).hasSizeGreaterThanOrEqualTo(60);
        assertThat(likes).noneSatisfy(l -> assertThat(l.getUser().getId()).isEqualTo(l.getQuote().getUser().getId()));
        assertThat(quoteCommentRepository.findAll().stream()
                .filter(c -> readers.containsKey(c.getQuote().getUser().getId())).count()).isEqualTo(7);
    }

    @Test
    @DisplayName("다시 실행해도 아무것도 늘지 않는다 (멱등)")
    void idempotent() throws Exception {
        long users = userRepository.count();
        long completions = bookCompletionRepository.count();
        long quotes = quoteRepository.count();
        long likes = quoteLikeRepository.count();
        long comments = quoteCommentRepository.count();

        readerSeedInitializer.run(null);

        assertThat(userRepository.count()).isEqualTo(users);
        assertThat(bookCompletionRepository.count()).isEqualTo(completions);
        assertThat(quoteRepository.count()).isEqualTo(quotes);
        assertThat(quoteLikeRepository.count()).isEqualTo(likes);
        assertThat(quoteCommentRepository.count()).isEqualTo(comments);
    }

    @Test
    @DisplayName("'n달 전 d일' 날짜 계산: 말일 보정, 이번 달의 앞날은 오늘로")
    void completedAtHelper() {
        LocalDate today = LocalDate.of(2026, 3, 9);
        assertThat(ReaderSeedInitializer.completedAt(today, 0, 3)).isEqualTo(LocalDate.of(2026, 3, 3));
        assertThat(ReaderSeedInitializer.completedAt(today, 0, 25)).isEqualTo(today);
        assertThat(ReaderSeedInitializer.completedAt(today, 1, 30)).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(ReaderSeedInitializer.completedAt(today, 3, 31)).isEqualTo(LocalDate.of(2025, 12, 31));
    }
}
