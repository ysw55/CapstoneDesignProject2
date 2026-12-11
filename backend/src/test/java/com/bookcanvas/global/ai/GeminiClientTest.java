package com.bookcanvas.global.ai;

import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Gemini generateContent 호출 · 응답 해석 (가짜 서버 사용 — 실제 Gemini 를 부르지 않는다) */
class GeminiClientTest {

    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";

    private MockRestServiceServer server;

    private GeminiClient client(String apiKey, String model) {
        RestClient.Builder builder = RestClient.builder().baseUrl(GeminiClient.BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        return new GeminiClient(builder.build(), apiKey, model);
    }

    @Test
    @DisplayName("키는 헤더로 보내고, 지시문 · 입력 · 생성 설정을 담아 부르고, 생각 조각을 뺀 글만 돌려준다")
    void generate() {
        GeminiClient client = client("test-key", "gemini-2.5-flash");
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("지시문"))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("입력"))
                .andExpect(jsonPath("$.generationConfig.maxOutputTokens").value(256))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig.thinkingBudget").value(0))
                .andRespond(withSuccess("""
                        { "candidates": [ { "finishReason": "STOP", "content": { "role": "model", "parts": [
                            { "text": "생각 중…", "thought": true },
                            { "text": "  지친 마음에 " },
                            { "text": "조용히 기대어 쉬어 가요.  " }
                        ] } } ] }
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.generate("지시문", "입력", 0.9, 256)).isEqualTo("지친 마음에 조용히 기대어 쉬어 가요.");
        server.verify();
    }

    @Test
    @DisplayName("flash 가 아닌 모델에는 생각 끄기 설정을 보내지 않는다 (pro 는 끌 수 없어 오류가 나므로)")
    void noThinkingConfigForPro() {
        GeminiClient client = client("test-key", "gemini-2.5-pro");
        server.expect(requestTo(URL.replace("flash", "pro")))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig").doesNotExist())
                .andRespond(withSuccess("""
                        { "candidates": [ { "content": { "parts": [ { "text": "좋아요" } ] } } ] }
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.generate("지시문", "입력", 0.9, 256)).isEqualTo("좋아요");
    }

    @Test
    @DisplayName("키가 없으면 부르지 않고 503")
    void noKey() {
        GeminiClient client = client(" ", "gemini-2.5-flash");
        server.expect(never(), anything());

        assertThat(client.isAvailable()).isFalse();
        assertThatThrownBy(() -> client.generate("지시문", "입력", 0.9, 256))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        server.verify();
    }

    @Test
    @DisplayName("호출 한도(429) · 키 오류(403) · 서버 오류는 '지금은 쓸 수 없음'(503)")
    void httpErrors() {
        for (HttpStatus status : new HttpStatus[]{HttpStatus.TOO_MANY_REQUESTS, HttpStatus.FORBIDDEN, HttpStatus.INTERNAL_SERVER_ERROR}) {
            GeminiClient client = client("test-key", "gemini-2.5-flash");
            server.expect(requestTo(URL)).andRespond(withStatus(status));

            assertThatThrownBy(() -> client.generate("지시문", "입력", 0.9, 256))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        }
    }

    @Test
    @DisplayName("안전 필터 · 인용 차단 등으로 글이 없으면 '만들지 못함'(502)")
    void blocked() {
        GeminiClient client = client("test-key", "gemini-2.5-flash");
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                { "candidates": [ { "finishReason": "RECITATION" } ], "promptFeedback": {} }
                """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generate("지시문", "입력", 0.9, 256))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.AI_SUGGESTION_FAILED);
    }

    @Test
    @DisplayName("그림 생성: 참고 이미지 · IMAGE 응답 설정을 보내고 inlineData 그림을 돌려준다, 429 는 한도 초과 예외")
    void generateImage() {
        GeminiClient client = client("test-key", "gemini-2.5-flash");
        String imageUrl = URL.replace("gemini-2.5-flash", "gemini-2.5-flash-image");
        server.expect(requestTo(imageUrl))
                .andExpect(jsonPath("$.contents[0].parts[0].inlineData.mimeType").value("image/jpeg"))
                .andExpect(jsonPath("$.contents[0].parts[1].text").value("그려 줘"))
                .andExpect(jsonPath("$.generationConfig.responseModalities[0]").value("IMAGE"))
                .andExpect(jsonPath("$.generationConfig.imageConfig.aspectRatio").value("21:9"))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig").doesNotExist())
                .andRespond(withSuccess("""
                        { "candidates": [ { "content": { "parts": [
                            { "text": "여기 있어요" },
                            { "inlineData": { "mimeType": "image/png", "data": "AQID" } }
                        ] } } ] }
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(imageUrl))
                .andRespond(withStatus(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON).body("{\"error\":{\"code\":429}}"));

        GeminiClient.InlineImage ref = new GeminiClient.InlineImage("image/jpeg", new byte[]{9});
        GeminiClient.InlineImage art = client.generateImage("gemini-2.5-flash-image", "그려 줘", ref, "21:9");
        assertThat(art.mimeType()).isEqualTo("image/png");
        assertThat(art.data()).containsExactly(1, 2, 3);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.generateImage("gemini-2.5-flash-image", "그려 줘", null, "21:9"))
                .isInstanceOf(GeminiQuotaExceededException.class);
        server.verify();
    }

    @Test
    @DisplayName("모델을 골라 부를 수 있고, 생각을 켜면 생각 끄기 설정을 보내지 않는다")
    void generateJsonWithModel() {
        GeminiClient client = client("test-key", "gemini-2.5-flash");
        server.expect(requestTo(URL.replace("gemini-2.5-flash", "gemini-3.5-flash")))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andRespond(withSuccess("""
                        { "candidates": [ { "content": { "parts": [ { "text": "{\\"a\\":1}" } ] } } ] }
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.generateJson("gemini-3.5-flash", true, "지시", "입력", null,
                java.util.Map.of("type", "OBJECT"), 0.5, 100)).isEqualTo("{\"a\":1}");
        server.verify();
    }
}
