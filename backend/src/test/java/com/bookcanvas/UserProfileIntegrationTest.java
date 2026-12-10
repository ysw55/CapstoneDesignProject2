package com.bookcanvas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 다른 사람 프로필 (프로필 카드 · 공개 책장 · 남긴 글) 통합 테스트 (H2)
 */
@SpringBootTest(properties = "app.book-search.yes24-api-key=")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserProfileIntegrationTest {

    private static final String REVIEW = "다".repeat(210);

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private ResultActions call(HttpMethod method, String url, Object body, String token) throws Exception {
        var req = request(method, url);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mockMvc.perform(req);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private record Member(String token, long id) {
    }

    private Member signup(String nickname) throws Exception {
        String email = UUID.randomUUID().toString().substring(0, 8) + "@profile.test";
        String token = json(call(HttpMethod.POST, "/api/auth/signup",
                Map.of("email", email, "password", "reading123", "username", nickname), null)
                .andExpect(status().isCreated())).get("accessToken").asText();
        long id = json(call(HttpMethod.GET, "/api/auth/me", null, token)).get("userId").asLong();
        return new Member(token, id);
    }

    private long shelfBook(Member m, String title) throws Exception {
        return json(call(HttpMethod.POST, "/api/books/completions",
                Map.of("title", title, "author", "테스트 작가", "completedAt", "2026-10-01", "coverColor", "#212529"), m.token())
                .andExpect(status().isCreated())).get("completionId").asLong();
    }

    private long post(Member m, String content) throws Exception {
        return json(call(HttpMethod.POST, "/api/quotes",
                Map.of("bookTitle", "데미안", "author", "헤세", "content", content, "tagName", "위로가 필요할 때"), m.token())
                .andExpect(status().isCreated())).get("quoteId").asLong();
    }

    @Test
    @DisplayName("프로필 카드: 닉네임 · 스킨 · 책 수(보관함 제외) · 인증 수 · 글 수, 이메일은 없고, 비로그인도 보며 내 프로필이면 mine")
    void profileCard() throws Exception {
        Member owner = signup("서재주인");
        Member viewer = signup("구경꾼");
        shelfBook(owner, "꽂아 둔 책");
        long archived = shelfBook(owner, "보관한 책");
        call(HttpMethod.POST, "/api/books/completions/" + archived + "/archive", null, owner.token()).andExpect(status().isOk());
        call(HttpMethod.POST, "/api/books/completion",
                Map.of("title", "인증한 책", "author", "테스트 작가", "reviewText", REVIEW), owner.token())
                .andExpect(status().isCreated());
        post(owner, "첫 문장");
        post(owner, "둘째 문장");

        JsonNode profile = json(call(HttpMethod.GET, "/api/users/" + owner.id() + "/profile", null, viewer.token())
                .andExpect(status().isOk()));
        assertThat(profile.get("nickname").asText()).isEqualTo("서재주인");
        assertThat(profile.get("bookCount").asLong()).isEqualTo(2);       // 꽂아 둔 책 + 인증한 책 (보관함 제외)
        assertThat(profile.get("certifiedBookCount").asLong()).isEqualTo(1);
        assertThat(profile.get("quoteCount").asLong()).isEqualTo(2);
        assertThat(profile.get("mine").asBoolean()).isFalse();
        assertThat(profile.has("skin")).isTrue();
        assertThat(profile.toString()).doesNotContain("@profile.test");

        call(HttpMethod.GET, "/api/users/" + owner.id() + "/profile", null, null).andExpect(status().isOk());
        call(HttpMethod.GET, "/api/users/" + owner.id() + "/profile", null, owner.token())
                .andExpect(jsonPath("$.mine").value(true));
    }

    @Test
    @DisplayName("공개 책장: 책장 순서와 꽂힌 책만 (보관함 제외), 독후감 없이 읽기 전용 정보만")
    void bookcase() throws Exception {
        Member owner = signup("책장주인");
        long kept = shelfBook(owner, "남은 책");
        long archived = shelfBook(owner, "숨긴 책");
        call(HttpMethod.POST, "/api/books/completions/" + archived + "/archive", null, owner.token()).andExpect(status().isOk());

        JsonNode bookcase = json(call(HttpMethod.GET, "/api/users/" + owner.id() + "/books", null, null).andExpect(status().isOk()));
        assertThat(bookcase.get("shelves")).isNotEmpty();
        assertThat(bookcase.get("books")).hasSize(1);
        JsonNode book = bookcase.get("books").get(0);
        assertThat(book.get("completionId").asLong()).isEqualTo(kept);
        assertThat(book.at("/book/title").asText()).isEqualTo("남은 책");
        assertThat(book.get("shelfId").asLong()).isEqualTo(bookcase.get("shelves").get(0).get("shelfId").asLong());
        assertThat(bookcase.toString()).doesNotContain("reviewText").doesNotContain("숨긴 책");
    }

    @Test
    @DisplayName("남긴 글: 그 사람의 글만 최신순, 보는 사람 기준 좋아요 상태와 수 (지금은 글이 모두 공개)")
    void quotes() throws Exception {
        Member writer = signup("글쓴이");
        Member reader = signup("읽는이");
        long older = post(writer, "먼저 쓴 문장");
        long newer = post(writer, "나중에 쓴 문장");
        post(reader, "다른 사람 문장");
        call(HttpMethod.POST, "/api/quotes/" + older + "/like", null, reader.token()).andExpect(status().isOk());

        call(HttpMethod.GET, "/api/users/" + writer.id() + "/quotes", null, reader.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].quoteId").value(newer))
                .andExpect(jsonPath("$.content[1].quoteId").value(older))
                .andExpect(jsonPath("$.content[1].liked").value(true))
                .andExpect(jsonPath("$.content[1].likeCount").value(1))
                .andExpect(jsonPath("$.content[1].mine").value(false))
                .andExpect(jsonPath("$.content[0].author.username").value("글쓴이"));
        call(HttpMethod.GET, "/api/users/" + writer.id() + "/quotes", null, null)
                .andExpect(jsonPath("$.content[1].liked").value(false));
    }

    @Test
    @DisplayName("없는 사용자 · 서로 차단한 사용자는 404 PROFILE_NOT_FOUND")
    void notFoundAndBlocked() throws Exception {
        call(HttpMethod.GET, "/api/users/999999/profile", null, null)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
        call(HttpMethod.GET, "/api/users/999999/books", null, null).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/api/users/999999/quotes", null, null).andExpect(status().isNotFound());

        Member a = signup("차단한이");
        Member b = signup("차단된이");
        call(HttpMethod.POST, "/api/users/" + b.id() + "/block", null, a.token()).andExpect(status().is2xxSuccessful());
        call(HttpMethod.GET, "/api/users/" + b.id() + "/profile", null, a.token()).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/api/users/" + a.id() + "/quotes", null, b.token()).andExpect(status().isNotFound()); // 나를 차단한 사람
        call(HttpMethod.GET, "/api/users/" + b.id() + "/profile", null, null).andExpect(status().isOk()); // 비로그인은 그대로
    }

    @Test
    @DisplayName("피드 글의 작성자 정보에 적용 중인 책 완독 테마 자리가 있고 이메일은 없다")
    void feedAuthorInfo() throws Exception {
        Member writer = signup("피드작가");
        post(writer, "피드에 보일 문장");
        JsonNode author = json(call(HttpMethod.GET, "/api/users/" + writer.id() + "/quotes", null, null)).at("/content/0/author");
        assertThat(author.get("userId").asLong()).isEqualTo(writer.id());
        assertThat(author.has("bookTheme")).isTrue();
        assertThat(author.toString()).doesNotContain("@profile.test");
    }
}
