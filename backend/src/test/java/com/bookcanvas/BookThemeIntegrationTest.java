package com.bookcanvas;

import com.bookcanvas.domain.book.entity.Book;
import com.bookcanvas.domain.book.repository.BookRepository;
import com.bookcanvas.domain.booktheme.BookProfileTheme;
import com.bookcanvas.domain.booktheme.BookProfileThemeRepository;
import com.bookcanvas.domain.booktheme.BookThemeGenerator;
import com.bookcanvas.domain.booktheme.BookThemePurchaseRepository;
import com.bookcanvas.domain.booktheme.BookThemeService;
import com.bookcanvas.global.ai.GeminiClient;
import com.bookcanvas.global.ai.GeminiQuotaExceededException;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.bookcanvas.domain.book.service.BookCompletionService;
import com.bookcanvas.domain.shop.ShopService;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 책 완독 테마 통합 테스트 (H2 전용 DB, Gemini 는 가짜).
 * 테스트끼리 데이터가 남으므로 책 제목 · 이메일은 테스트마다 다르게 쓴다.
 */
@SpringBootTest(properties = {
        "app.book-search.yes24-api-key=",
        "spring.datasource.url=jdbc:h2:mem:booktheme;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookThemeIntegrationTest {

    private static final String AI_JSON = """
            {"themeName":"%s","mood":"표지 감성 테마예요","backgroundColors":["#0B1A3A","#27346B","#6C63B5"],
             "gradientAngle":160,"motif":"STARS","motifColor":"#FFFFFF","motifOpacity":0.35,
             "borderColors":["#E8C766","#6C63B5"],"borderStyle":"GRADIENT","ornament":"STAR",
             "ornamentColor":"#E8C766","accentColor":"#E8C766"}""";
    private static final String REVIEW = "가".repeat(210);

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired BookThemeService bookThemeService;
    @Autowired BookThemeGenerator bookThemeGenerator;
    @Autowired BookProfileThemeRepository themeRepository;
    @Autowired BookRepository bookRepository;
    @Autowired BookThemePurchaseRepository purchaseRepository;
    @Autowired UserRepository userRepository;
    @MockBean GeminiClient geminiClient;

    @BeforeEach
    void aiWorks() {
        reset(geminiClient);
        given(geminiClient.isAvailable()).willReturn(true);
        given(geminiClient.generateJson(anyString(), anyBoolean(), anyString(), anyString(), any(), any(), anyDouble(), anyInt()))
                .willReturn(AI_JSON.formatted("코스모스"));
    }

    private void aiReturns(String themeName) {
        willReturn(AI_JSON.formatted(themeName))
                .given(geminiClient).generateJson(anyString(), anyBoolean(), anyString(), anyString(), any(), any(), anyDouble(), anyInt());
    }

    private void aiFails() {
        willThrow(new BusinessException(ErrorCode.AI_SUGGESTION_UNAVAILABLE))
                .given(geminiClient).generateJson(anyString(), anyBoolean(), anyString(), anyString(), any(), any(), anyDouble(), anyInt());
    }

    private void verifyAiCalls(int count) {
        verify(geminiClient, times(count)).generateJson(anyString(), anyBoolean(), anyString(), anyString(), any(), any(), anyDouble(), anyInt());
    }

    // ── 요청 도우미 ──

    private ResultActions call(HttpMethod method, String url, Object body, String token) throws Exception {
        var req = request(method, url);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mockMvc.perform(req);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String signup() throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        return json(call(HttpMethod.POST, "/api/auth/signup",
                Map.of("email", id + "@theme.test", "password", "reading123", "username", "독자" + id), null)
                .andExpect(status().isCreated())).get("accessToken").asText();
    }

    private JsonNode certify(String token, String title) throws Exception {
        return json(call(HttpMethod.POST, "/api/books/completion",
                Map.of("title", title, "author", "테스트 작가", "reviewText", REVIEW), token)
                .andExpect(status().isCreated()));
    }

    /** 상점에서 완독 책 테마를 산다 */
    private ResultActions purchase(String token, long completionId) throws Exception {
        return call(HttpMethod.POST, "/api/shop/books/" + completionId + "/purchase", null, token);
    }

    /** 좋아요 등으로 포인트를 더 모은 상태를 만든다 */
    private void givePoints(String token, int point) throws Exception {
        String email = json(call(HttpMethod.GET, "/api/auth/me", null, token)).get("email").asText();
        User user = userRepository.findByEmail(email).orElseThrow();
        user.addRewardPoint(point);
        userRepository.save(user);
    }

    /** 완독 인증(+50P)에 모자란 포인트를 채워 그 책 테마를 100P 로 사고, 받은 테마를 돌려준다 */
    private JsonNode buy(String token, String title) throws Exception {
        long completionId = certify(token, title).get("completionId").asLong();
        givePoints(token, ShopService.BOOK_THEME_PRICE - BookCompletionService.COMPLETION_REWARD_POINT);
        return json(purchase(token, completionId).andExpect(status().isOk())).get("theme");
    }

    private ResultActions applyTheme(String token, Long themeId, String frame) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("bookThemeId", themeId);
        body.put("profileFrame", frame);
        return call(HttpMethod.PUT, "/api/auth/profile-skin", body, token);
    }

    // ── 테스트 ──

    @Test
    @DisplayName("처음 산 사람 때 AI 로 한 번 만들고, 같은 책을 산 다른 사람에게는 AI 없이 그대로 준다")
    void createdOnceAndShared() throws Exception {
        JsonNode theme = buy(signup(), "공유 테마 책");
        assertThat(theme.get("themeName").asText()).isEqualTo("코스모스");
        assertThat(theme.get("aiGenerated").asBoolean()).isTrue();
        assertThat(theme.at("/spec/background/colors").size()).isEqualTo(3);
        assertThat(theme.at("/spec/textColor").asText()).isEqualTo("#FFFFFF");

        JsonNode second = buy(signup(), "공유 테마 책");
        assertThat(second.get("themeId").asLong()).isEqualTo(theme.get("themeId").asLong());
        verifyAiCalls(1);
    }

    @Test
    @DisplayName("AI 가 실패해도 구매는 성공하고 기본 테마가 열리며, 다른 사람이 같은 책을 살 때 AI 테마로 바뀐다")
    void aiFailureDoesNotBreakPurchase() throws Exception {
        aiFails();
        String token = signup();
        JsonNode res = certify(token, "실패해도 괜찮은 책");
        assertThat(res.at("/reward/earnedPoint").asInt()).isEqualTo(50);
        givePoints(token, 50);
        JsonNode bought = json(purchase(token, res.get("completionId").asLong()).andExpect(status().isOk()));
        assertThat(bought.at("/user/rewardPoint").asInt()).isZero();
        assertThat(bought.at("/theme/aiGenerated").asBoolean()).isFalse();
        long themeId = bought.at("/theme/themeId").asLong();

        aiReturns("은하수");
        JsonNode again = buy(signup(), "실패해도 괜찮은 책");
        assertThat(again.get("themeId").asLong()).isEqualTo(themeId);
        assertThat(again.get("aiGenerated").asBoolean()).isTrue();
        assertThat(again.get("themeName").asText()).isEqualTo("은하수");
    }

    @Test
    @DisplayName("AI 키가 없으면 AI 를 부르지 않고 기본 테마, 백그라운드 재시도도 하지 않는다")
    void noKey() throws Exception {
        given(geminiClient.isAvailable()).willReturn(false);
        JsonNode res = buy(signup(), "키 없는 날의 책");
        assertThat(res.get("aiGenerated").asBoolean()).isFalse();
        assertThat(res.get("themeName").asText()).isNotBlank();
        assertThat(bookThemeService.upgradeOne()).isFalse();
        verifyAiCalls(0);
    }

    @Test
    @DisplayName("목록 · 적용: 내가 산 책 테마만 보이고 적용되며 /me 에 보이고, 남의 테마 403 · 테두리와 함께 400 · 없는 id 404")
    void listAndApply() throws Exception {
        String me = signup();
        buy(me, "내가 읽은 책 하나");
        buy(me, "내가 읽은 책 둘");
        certify(me, "아직 안 산 책"); // 인증만 한 책은 목록에 없다
        JsonNode themes = json(call(HttpMethod.GET, "/api/books/completions/themes", null, me).andExpect(status().isOk()));
        assertThat(themes).hasSize(2);
        assertThat(themes.get(0).get("bookTitle").asText()).isEqualTo("내가 읽은 책 둘"); // 최근 인증 순
        long mine = themes.get(0).get("themeId").asLong();

        applyTheme(me, mine, null).andExpect(status().isOk()).andExpect(jsonPath("$.bookTheme.themeId").value(mine));
        call(HttpMethod.GET, "/api/auth/me", null, me)
                .andExpect(jsonPath("$.bookTheme.bookTitle").value("내가 읽은 책 둘"))
                .andExpect(jsonPath("$.bookTheme.spec.border.style").value("GRADIENT"));

        String other = signup();
        buy(other, "남이 읽은 책");
        long others = json(call(HttpMethod.GET, "/api/books/completions/themes", null, other)).get(0).get("themeId").asLong();
        applyTheme(me, others, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("BOOK_THEME_LOCKED"));
        applyTheme(me, 999_999L, null).andExpect(status().isNotFound());

        call(HttpMethod.POST, "/api/shop/items/DEMIAN/purchase", null, me).andExpect(status().isOk()); // 0P 테두리 (예전 상품 API)
        applyTheme(me, mine, "DEMIAN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BOOK_THEME_WITH_FRAME"));

        applyTheme(me, null, null).andExpect(status().isOk()).andExpect(jsonPath("$.bookTheme").doesNotExist());
    }

    @Test
    @DisplayName("백그라운드 재시도: 기본 테마를 AI 테마로 바꾸고, 계속 실패하면 3번까지만 시도")
    void upgradeOne() throws Exception {
        given(geminiClient.isAvailable()).willReturn(false);
        long themeId = buy(signup(), "나중에 바뀔 책").at("/themeId").asLong();
        // 다른 테스트가 남긴 기본 테마가 먼저 뽑힐 수 있으므로, 이 책이 바뀔 때까지 돌린다
        given(geminiClient.isAvailable()).willReturn(true);
        aiReturns("새벽 숲");
        for (int i = 0; i < 20 && !themeRepository.findById(themeId).orElseThrow().isAiGenerated(); i++) {
            bookThemeService.upgradeOne();
        }
        BookProfileTheme upgraded = themeRepository.findById(themeId).orElseThrow();
        assertThat(upgraded.isAiGenerated()).isTrue();
        assertThat(upgraded.getThemeName()).isEqualTo("새벽 숲");

        given(geminiClient.isAvailable()).willReturn(false);
        long failing = buy(signup(), "끝내 AI 가 안 되는 책").at("/themeId").asLong();
        given(geminiClient.isAvailable()).willReturn(true);
        aiFails();
        for (int i = 0; i < 30; i++) bookThemeService.upgradeOne();
        BookProfileTheme gaveUp = themeRepository.findById(failing).orElseThrow();
        assertThat(gaveUp.isAiGenerated()).isFalse();
        assertThat(gaveUp.getAiAttempts()).isEqualTo(3);
    }

    @Test
    @DisplayName("AI 가 실패하면 백그라운드 재시도는 잠시 쉬고(시도 횟수를 아낌), 성공하면 다시 바로 돈다")
    void upgradeBacksOffAfterFailure() throws Exception {
        given(geminiClient.isAvailable()).willReturn(false);
        buy(signup(), "쉬어 가는 책");
        given(geminiClient.isAvailable()).willReturn(true);
        aiFails();
        ReflectionTestUtils.setField(bookThemeService, "failureBackoffMs", 60_000L);
        try {
            assertThat(bookThemeService.upgradeOne()).isTrue();  // 시도했다가 실패
            assertThat(bookThemeService.upgradeOne()).isFalse(); // 쉬는 중이라 시도 안 함
            verifyAiCalls(1);
        } finally {
            ReflectionTestUtils.setField(bookThemeService, "failureBackoffMs", 0L);
            ReflectionTestUtils.setField(bookThemeService, "pausedUntil", 0L);
            ReflectionTestUtils.setField(bookThemeService, "consecutiveFailures", 0);
        }
    }

    private void resetPause() {
        ReflectionTestUtils.setField(bookThemeService, "pausedUntil", 0L);
        ReflectionTestUtils.setField(bookThemeService, "imagePausedUntil", 0L);
        ReflectionTestUtils.setField(bookThemeService, "consecutiveFailures", 0);
    }

    @Test
    @DisplayName("호출 한도 초과(429)는 시도 횟수로 세지 않고 한동안 멈춘다 — 구매는 그대로 성공")
    void quotaExceededPausesWithoutCountingAttempt() throws Exception {
        willThrow(new GeminiQuotaExceededException("gemini-3.5-flash"))
                .given(geminiClient).generateJson(anyString(), anyBoolean(), anyString(), anyString(), any(), any(), anyDouble(), anyInt());
        try {
            long themeId = buy(signup(), "한도 넘은 날의 책").get("themeId").asLong();
            assertThat(themeRepository.findById(themeId).orElseThrow().getAiAttempts()).isZero();
            assertThat(bookThemeService.upgradeOne()).isFalse(); // 쉬는 중
            verifyAiCalls(1);
        } finally {
            resetPause();
        }
    }

    @Test
    @DisplayName("그림 모델이 있으면 AI 테마 뒤에 배너 그림을 그려 저장하고, 공개 주소로 JPEG 를 준다")
    void bannerArt() throws Exception {
        ReflectionTestUtils.setField(bookThemeGenerator, "imageModel", "gemini-2.5-flash-image");
        try {
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(42, 18, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(img, "png", png);
            given(geminiClient.generateImage(anyString(), anyString(), any(), anyString()))
                    .willReturn(new GeminiClient.InlineImage("image/png", png.toByteArray()));

            JsonNode theme = buy(signup(), "그림이 있는 책");
            String url = theme.get("bannerImageUrl").asText();
            assertThat(url).startsWith("/api/book-themes/" + theme.get("themeId").asLong() + "/banner?v=");

            var res = mockMvc.perform(request(HttpMethod.GET, url)).andExpect(status().isOk()).andReturn().getResponse();
            assertThat(res.getContentType()).isEqualTo("image/jpeg");
            assertThat(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(res.getContentAsByteArray())).getWidth()).isEqualTo(42);
            mockMvc.perform(request(HttpMethod.GET, "/api/book-themes/999999/banner")).andExpect(status().isNotFound());

            // 그림 모델 한도 초과: 테마는 그대로, 그림 없이 (표지로 보여 줌)
            willThrow(new GeminiQuotaExceededException("gemini-2.5-flash-image"))
                    .given(geminiClient).generateImage(anyString(), anyString(), any(), anyString());
            JsonNode noArt = buy(signup(), "그림이 없는 책");
            assertThat(noArt.get("aiGenerated").asBoolean()).isTrue();
            assertThat(noArt.get("bannerImageUrl").isNull()).isTrue();
        } finally {
            ReflectionTestUtils.setField(bookThemeGenerator, "imageModel", "");
            resetPause();
        }
    }

    @Test
    @DisplayName("같은 책이 동시에 완독돼도 AI 는 한 번만 부르고 모두 같은 테마를 받는다")
    void concurrentUnlockCallsAiOnce() throws Exception {
        Book book = bookRepository.save(Book.builder().title("동시에 읽은 책").author("테스트 작가").build());
        AtomicInteger calls = new AtomicInteger();
        willAnswer(inv -> {
            calls.incrementAndGet();
            Thread.sleep(300); // AI 가 느린 동안 다른 요청이 들어오도록
            return AI_JSON.formatted("동시성");
        }).given(geminiClient).generateJson(anyString(), anyBoolean(), anyString(), anyString(), any(), any(), anyDouble(), anyInt());

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> results = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return bookThemeService.unlockForPurchase(book.getId()).orElseThrow().themeId();
            }));
        }
        start.countDown();
        List<Long> ids = new java.util.ArrayList<>();
        for (Future<Long> f : results) ids.add(f.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(ids).containsOnly(ids.get(0));
        assertThat(calls.get()).isEqualTo(1);
    }

    // ── 상점 ──

    @Test
    @DisplayName("완독 인증만으로는 AI 를 부르지 않고 테마도 열리지 않으며, 상점에 미구매 상품으로 올라간다")
    void certifyOnlyListsInShop() throws Exception {
        String me = signup();
        call(HttpMethod.GET, "/api/shop", null, me).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        JsonNode res = certify(me, "상점에 오를 책");
        assertThat(res.has("unlockedTheme")).isFalse();
        certify(me, "상점에 오를 두 번째 책");
        verifyAiCalls(0);

        JsonNode items = json(call(HttpMethod.GET, "/api/shop", null, me).andExpect(status().isOk()));
        assertThat(items).hasSize(2);
        assertThat(items.get(0).get("bookTitle").asText()).isEqualTo("상점에 오를 두 번째 책"); // 최근 인증 순
        assertThat(items.get(1).get("bookCompletionId").asLong()).isEqualTo(res.get("completionId").asLong());
        assertThat(items.get(0).get("price").asInt()).isEqualTo(100);
        assertThat(items.get(0).get("purchased").asBoolean()).isFalse();
        assertThat(items.get(0).get("themeReady").asBoolean()).isFalse();
        assertThat(json(call(HttpMethod.GET, "/api/books/completions/themes", null, me))).isEmpty();
        call(HttpMethod.GET, "/api/shop", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("구매: 100P 차감 · 보유 표시 · 다시 사면 409, 남의 책 404 · 인증 전 책 400 · 포인트 부족 400 (포인트 그대로)")
    void purchaseRules() throws Exception {
        String me = signup();
        long first = certify(me, "살 책 하나").get("completionId").asLong();
        long second = certify(me, "살 책 둘").get("completionId").asLong(); // 100P
        givePoints(me, 100); // 받은 좋아요 등으로 200P

        JsonNode bought = json(purchase(me, first).andExpect(status().isOk()));
        assertThat(bought.at("/user/rewardPoint").asInt()).isEqualTo(100);
        assertThat(bought.at("/theme/bookTitle").asText()).isEqualTo("살 책 하나");
        assertThat(bought.at("/theme/aiGenerated").asBoolean()).isTrue();
        purchase(me, first).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BOOK_THEME_ALREADY_PURCHASED"));

        JsonNode items = json(call(HttpMethod.GET, "/api/shop", null, me));
        assertThat(items.get(1).get("purchased").asBoolean()).isTrue();
        assertThat(items.get(1).get("themeReady").asBoolean()).isTrue();
        assertThat(items.get(0).get("purchased").asBoolean()).isFalse();

        String other = signup();
        purchase(other, second).andExpect(status().isNotFound());

        // 책장에만 꽂은(인증 전) 책
        long shelfOnly = json(call(HttpMethod.POST, "/api/books/completions",
                Map.of("title", "아직 읽는 책", "author", "테스트 작가", "completedAt", "2026-10-01", "coverColor", "#212529"), me)
                .andExpect(status().isCreated())).get("completionId").asLong();
        purchase(me, shelfOnly).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BOOK_THEME_NOT_CERTIFIED"));

        // 남은 100P 를 테두리에 쓰면 두 번째 책은 살 수 없다
        call(HttpMethod.POST, "/api/shop/items/GOLD_RING/purchase", null, me).andExpect(status().isOk());
        purchase(me, second).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("NOT_ENOUGH_POINT"));
        call(HttpMethod.GET, "/api/auth/me", null, me).andExpect(jsonPath("$.rewardPoint").value(0));
        assertThat(json(call(HttpMethod.GET, "/api/books/completions/themes", null, me))).hasSize(1);
    }

    @Test
    @DisplayName("다른 사람이 먼저 산 책은 상점에 '준비됨'으로 보이고, 사면 AI 없이 같은 테마를 바로 받는다")
    void sharedThemeIsReadyInShop() throws Exception {
        long themeId = buy(signup(), "먼저 산 사람의 책").get("themeId").asLong();
        verifyAiCalls(1);

        String me = signup();
        long completionId = certify(me, "먼저 산 사람의 책").get("completionId").asLong();
        givePoints(me, 50);
        assertThat(json(call(HttpMethod.GET, "/api/shop", null, me)).get(0).get("themeReady").asBoolean()).isTrue();
        JsonNode theme = json(purchase(me, completionId).andExpect(status().isOk())).get("theme");
        assertThat(theme.get("themeId").asLong()).isEqualTo(themeId);
        assertThat(theme.get("generating").asBoolean()).isFalse();
        verifyAiCalls(1);
    }

    @Test
    @DisplayName("백그라운드 AI 는 아무도 사지 않은 책의 기본 테마를 건드리지 않는다")
    void upgradeSkipsUnpurchased() throws Exception {
        String me = signup();
        certify(me, "아무도 안 산 책");
        Book book = bookRepository.findAll().stream().filter(b -> b.getTitle().equals("아무도 안 산 책")).findFirst().orElseThrow();
        given(geminiClient.isAvailable()).willReturn(false);
        long themeId = bookThemeService.unlockForPurchase(book.getId()).orElseThrow().themeId(); // 구매 기록 없이 테마만
        given(geminiClient.isAvailable()).willReturn(true);
        for (int i = 0; i < 30; i++) bookThemeService.upgradeOne();
        BookProfileTheme untouched = themeRepository.findById(themeId).orElseThrow();
        assertThat(untouched.isAiGenerated()).isFalse();
        assertThat(untouched.getAiAttempts()).isZero();
    }

    @Test
    @DisplayName("상점 개편 전 데이터: AI 테마가 있던 완독 책은 0P 구매 기록으로 옮겨 계속 쓰고, 한 번만 옮긴다")
    void legacyThemesBecomePurchases() throws Exception {
        String me = signup();
        certify(me, "개편 전에 읽은 책");
        Book book = bookRepository.findAll().stream().filter(b -> b.getTitle().equals("개편 전에 읽은 책")).findFirst().orElseThrow();
        bookThemeService.unlockForPurchase(book.getId()); // 예전처럼 인증과 함께 AI 테마가 만들어져 있던 상태
        purchaseRepository.deleteAll(); // 상점 개편 직전: 구매 기록이 하나도 없음

        assertThat(bookThemeService.grantLegacyPurchases()).isPositive();
        JsonNode themes = json(call(HttpMethod.GET, "/api/books/completions/themes", null, me));
        assertThat(themes).hasSize(1);
        assertThat(themes.get(0).get("bookTitle").asText()).isEqualTo("개편 전에 읽은 책");
        assertThat(json(call(HttpMethod.GET, "/api/shop", null, me)).get(0).get("purchased").asBoolean()).isTrue();
        assertThat(bookThemeService.grantLegacyPurchases()).isZero(); // 두 번째부터는 건너뜀
    }
}
