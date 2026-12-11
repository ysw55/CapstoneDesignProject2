package com.bookcanvas;

import com.bookcanvas.domain.book.service.BookCoverColorExtractorService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 커뮤니티 검색 통합 테스트 (H2) — {@code GET /api/quotes?searchType=...&keyword=...}
 */
@SpringBootTest(properties = "app.book-search.yes24-api-key=")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class QuoteSearchIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    // 실제 표지 서버를 부르지 않도록 가짜로 바꿔요
    @MockBean BookCoverColorExtractorService colorExtractor;

    private String minseo;   // 책읽는민서
    private String haneul;   // 문장수집가하늘
    private long almondComfortTagId;

    private ResultActions call(HttpMethod method, String url, Object body, String token) throws Exception {
        var req = request(method, url);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mockMvc.perform(req);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String signup(String email, String username) throws Exception {
        return json(call(HttpMethod.POST, "/api/auth/signup",
                Map.of("email", email, "password", "reading123", "username", username), null)
                .andExpect(status().isCreated())).get("accessToken").asText();
    }

    private JsonNode write(String token, String title, String author, String content, String tag) throws Exception {
        return json(call(HttpMethod.POST, "/api/quotes",
                Map.of("bookTitle", title, "author", author, "content", content, "tagName", tag), token)
                .andExpect(status().isCreated()));
    }

    /** 검색 요청 — "searchType=USER&keyword=민서" 처럼 적으면 값은 그대로(인코딩 없이) 파라미터로 보내요 */
    private ResultActions searchCall(String query, String token) throws Exception {
        var req = get("/api/quotes");
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            req.param(pair.substring(0, eq), pair.substring(eq + 1));
        }
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mockMvc.perform(req);
    }

    /** 검색 결과의 문장 목록 (최신순) */
    private List<String> search(String query, String token) throws Exception {
        JsonNode body = json(searchCall(query, token).andExpect(status().isOk()));
        return body.get("content").findValuesAsText("content");
    }

    @BeforeEach
    void setUp() throws Exception {
        minseo = signup("minseo@search.test", "책읽는민서");
        haneul = signup("haneul@search.test", "문장수집가하늘");

        almondComfortTagId = write(minseo, "아몬드", "손원평", "민서-아몬드-위로", "위로가 필요할 때")
                .get("tags").get(0).get("tagId").asLong();
        write(haneul, "아몬드", "손원평", "하늘-아몬드-여유", "여유가 필요할 때");
        write(haneul, "데미안", "헤르만 헤세", "하늘-데미안", "위로가 필요할 때");
        write(minseo, "Harry Potter", "J.K. Rowling", "민서-해리포터", "여유가 필요할 때");
    }

    @Test
    @DisplayName("책 제목 검색: 부분 일치 · 최신순, searchType 을 빼면 책 제목 기준, 대소문자 구분 없음")
    void searchByTitle() throws Exception {
        assertThat(search("searchType=BOOK_TITLE&keyword=아몬", null))
                .containsExactly("하늘-아몬드-여유", "민서-아몬드-위로");
        assertThat(search("keyword=  아몬드 ", null)) // 앞뒤 공백은 지워요
                .containsExactly("하늘-아몬드-여유", "민서-아몬드-위로");
        assertThat(search("searchType=book_title&keyword=harry", null)).containsExactly("민서-해리포터");
    }

    @Test
    @DisplayName("유저 검색: 닉네임에 검색어가 들어간 작성자의 글")
    void searchByUser() throws Exception {
        assertThat(search("searchType=USER&keyword=민서", null))
                .containsExactly("민서-해리포터", "민서-아몬드-위로");
    }

    @Test
    @DisplayName("저자 검색: 저자 이름에 검색어가 들어간 책의 글")
    void searchByAuthor() throws Exception {
        assertThat(search("searchType=AUTHOR&keyword=손원평", null))
                .containsExactly("하늘-아몬드-여유", "민서-아몬드-위로");
        assertThat(search("searchType=AUTHOR&keyword=rowling", null)).containsExactly("민서-해리포터");
    }

    @Test
    @DisplayName("결과 없음 · % 같은 특수 문자는 글자 그대로 · 빈 검색어는 전체 피드 · 모르는 기준은 400")
    void noResultAndEdgeCases() throws Exception {
        searchCall("searchType=BOOK_TITLE&keyword=없는책", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        assertThat(search("keyword=%", null)).isEmpty();
        assertThat(search("keyword=_", null)).isEmpty();

        assertThat(search("searchType=USER&keyword=   ", null)).hasSize(4);

        searchCall("searchType=CONTENT&keyword=아몬드", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SEARCH_TYPE"));
    }

    @Test
    @DisplayName("차단한 사용자의 글은 검색 결과에서도 빠져요")
    void blockedUserExcluded() throws Exception {
        String reader = signup("reader@search.test", "독자");
        long haneulId = json(searchCall("searchType=USER&keyword=하늘", null))
                .get("content").get(0).get("author").get("userId").asLong();

        call(HttpMethod.POST, "/api/users/" + haneulId + "/block", null, reader).andExpect(status().isNoContent());

        assertThat(search("keyword=아몬드", reader)).containsExactly("민서-아몬드-위로");
        assertThat(search("searchType=USER&keyword=하늘", reader)).isEmpty();
        // 차단하지 않은 사람에게는 그대로 보여요
        assertThat(search("keyword=아몬드", null)).hasSize(2);
    }

    @Test
    @DisplayName("상황 태그와 함께 고르면 AND 조건")
    void searchWithTag() throws Exception {
        assertThat(search("keyword=아몬드&tagIds=" + almondComfortTagId, null)).containsExactly("민서-아몬드-위로");
        assertThat(search("searchType=USER&keyword=하늘&tagIds=" + almondComfortTagId, null)).containsExactly("하늘-데미안");
    }
}
