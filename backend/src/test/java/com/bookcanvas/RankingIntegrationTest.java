package com.bookcanvas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 랭킹 API 통합 테스트 (H2)
 *
 * <pre>
 *   책장 기록                        2026-09   2026-10   2026-11   합계
 *   데미안   (A, B, C)                          A         B, C       3
 *   모모     (A, B)                             B         A          2
 *   어린 왕자 (A)                       A                            1
 *
 *   좋아요: 어린 왕자 글(A 작성) ← B, C = 2 / 모모 글(B 작성) ← A = 1 / 어린 왕자 글(C 작성) = 0
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RankingIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private String tokenA, tokenB, tokenC;

    private JsonNode postJson(String url, Object body, String token) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        String json = mockMvc.perform(req).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.isEmpty() ? null : objectMapper.readTree(json);
    }

    private String signup(String email, String name) throws Exception {
        return postJson("/api/auth/signup", Map.of("email", email, "password", "reading123", "username", name), null)
                .get("accessToken").asText();
    }

    private void shelf(String token, String title, String author, String date) throws Exception {
        postJson("/api/books/completions", Map.of("title", title, "author", author, "completedAt", date), token);
    }

    private long quote(String token, String title, String author, String content) throws Exception {
        return postJson("/api/quotes",
                Map.of("bookTitle", title, "author", author, "content", content, "tagName", "위로가 필요할 때"), token)
                .get("quoteId").asLong();
    }

    private void like(String token, long quoteId) throws Exception {
        postJson("/api/quotes/" + quoteId + "/like", Map.of(), token);
    }

    private JsonNode ranking(String query) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/rankings/books" + query))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static String titles(JsonNode res) {
        StringBuilder sb = new StringBuilder();
        res.get("items").forEach(i -> sb.append(i.get("rank").asInt()).append(':').append(i.at("/book/title").asText()).append(' '));
        return sb.toString().trim();
    }

    @BeforeEach
    void setUp() throws Exception {
        tokenA = signup("rank-a@bookcanvas.com", "랭킹A");
        tokenB = signup("rank-b@bookcanvas.com", "랭킹B");
        tokenC = signup("rank-c@bookcanvas.com", "랭킹C");

        shelf(tokenA, "데미안", "헤르만 헤세", "2026-10-05");
        shelf(tokenB, "데미안", "헤르만 헤세", "2026-11-03");
        shelf(tokenC, "데미안", "헤르만 헤세", "2026-11-10");
        shelf(tokenA, "모모", "미하엘 엔데", "2026-11-01");
        shelf(tokenB, "모모", "미하엘 엔데", "2026-10-20");
        shelf(tokenA, "어린 왕자", "생텍쥐페리", "2026-09-01");

        long princeByA = quote(tokenA, "어린 왕자", "생텍쥐페리", "가장 중요한 것은 눈에 보이지 않아.");
        long momoByB = quote(tokenB, "모모", "미하엘 엔데", "다음 걸음만 생각해.");
        quote(tokenC, "어린 왕자", "생텍쥐페리", "좋아요 없는 글");
        like(tokenB, princeByA);
        like(tokenC, princeByA);
        like(tokenA, momoByB);
    }

    @Test
    @DisplayName("전체: 역대 독자 수 순 — 데미안(3) > 모모(2) > 어린 왕자(1)")
    void all() throws Exception {
        JsonNode res = ranking("?type=all");

        assertThat(res.get("type").asText()).isEqualTo("all");
        assertThat(res.get("month").isNull()).isTrue();
        assertThat(titles(res)).isEqualTo("1:데미안 2:모모 3:어린 왕자");
        assertThat(res.at("/items/0/score").asLong()).isEqualTo(3);
        assertThat(res.at("/items/0/readerCount").asLong()).isEqualTo(3);
        // 보조 숫자: 모모 글이 받은 좋아요 1
        assertThat(res.at("/items/1/likeCount").asLong()).isEqualTo(1);
    }

    @Test
    @DisplayName("월간: 그 달 완독 독자만 센다 — 11월 데미안(2) > 모모(1), 9월에 읽은 어린 왕자는 없음")
    void monthly() throws Exception {
        JsonNode nov = ranking("?type=monthly&month=2026-11");

        assertThat(nov.get("month").asText()).isEqualTo("2026-11");
        assertThat(titles(nov)).isEqualTo("1:데미안 2:모모");
        assertThat(nov.at("/items/0/score").asLong()).isEqualTo(2);       // 11월 독자
        assertThat(nov.at("/items/0/readerCount").asLong()).isEqualTo(3); // 전체 독자
    }

    @Test
    @DisplayName("월간: 점수가 같으면 같은 순위 — 10월 데미안(1) = 모모(1)")
    void monthlyTie() throws Exception {
        JsonNode oct = ranking("?type=monthly&month=2026-10");

        assertThat(titles(oct)).isEqualTo("1:데미안 1:모모");
    }

    @Test
    @DisplayName("추천 수: 책 글들의 좋아요 합계 순 + 가장 많이 받은 글이 대표 문장 — 좋아요 없는 책은 제외")
    void likes() throws Exception {
        JsonNode res = ranking("?type=likes");

        assertThat(titles(res)).isEqualTo("1:어린 왕자 2:모모");
        assertThat(res.at("/items/0/score").asLong()).isEqualTo(2);
        assertThat(res.at("/items/0/topQuote/content").asText()).isEqualTo("가장 중요한 것은 눈에 보이지 않아.");
        assertThat(res.at("/items/0/topQuote/username").asText()).isEqualTo("랭킹A");
        assertThat(res.at("/items/0/topQuote/likeCount").asLong()).isEqualTo(2);
    }

    @Test
    @DisplayName("limit 으로 개수 제한, 기준을 비우면 전체 랭킹")
    void limitAndDefault() throws Exception {
        JsonNode res = ranking("?limit=1");

        assertThat(res.get("type").asText()).isEqualTo("all");
        assertThat(res.get("items")).hasSize(1);
    }

    @Test
    @DisplayName("잘못된 기준·월은 400, 로그인 없이도 조회 가능")
    void validation() throws Exception {
        mockMvc.perform(get("/api/rankings/books?type=weekly"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RANKING_TYPE"));
        mockMvc.perform(get("/api/rankings/books?type=monthly&month=2026-13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RANKING_MONTH"));
        mockMvc.perform(get("/api/rankings/books?type=likes")).andExpect(status().isOk()); // 토큰 없음
    }
}
