package com.bookcanvas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 'AI 작성' 엔드포인트 통합 테스트 (H2).
 * application-local.yml 에 실제 키가 있어도 Gemini 를 부르지 않도록 키를 비운다 → 정상 흐름은 단위 테스트에서 확인.
 */
@SpringBootTest(properties = {"app.gemini.api-key=", "app.book-search.yes24-api-key="})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class QuoteSuggestionIntegrationTest {

    private static final String URL = "/api/quotes/ai-suggestion";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private ResultActions call(Object body, String token) throws Exception {
        var req = post(URL).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mockMvc.perform(req);
    }

    private String signup() throws Exception {
        String body = mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "ai@bookcanvas.com", "password", "reading123", "username", "AI독자"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode json = objectMapper.readTree(body);
        return json.get("accessToken").asText();
    }

    private static Map<String, Object> body(String bookTitle, String tagLabel) {
        Map<String, Object> body = new HashMap<>();
        body.put("bookTitle", bookTitle);
        body.put("author", "헤르만 헤세");
        body.put("tagLabel", tagLabel);
        return body;
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void requiresLogin() throws Exception {
        call(body("데미안", "위로가 필요할 때"), null).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("책이나 상황 태그가 비면 400, 없는 태그면 400 INVALID_TAG, 키가 없으면 503 AI_SUGGESTION_UNAVAILABLE")
    void validationAndUnavailable() throws Exception {
        String token = signup();

        call(body(" ", "위로가 필요할 때"), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        call(body("데미안", null), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        call(body("데미안", "없는 태그"), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TAG"));
        call(body("데미안", "위로가 필요할 때"), token)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_SUGGESTION_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("AI 작성을 지금은 쓸 수 없어요. 직접 적어 주세요."));
    }
}
