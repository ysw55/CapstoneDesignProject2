package com.bookcanvas.global.ai;

import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Google Gemini API 호출 ({@code POST /v1beta/models/{model}:generateContent})
 *
 * <p>브라우저가 직접 부르지 않고 서버가 대신 불러서 API Key 를 숨긴다. 키는 주소가 아니라
 * {@code x-goog-api-key} 헤더로 보내서 접속 로그에 남지 않게 한다.
 * 키가 없거나 호출이 실패하면 {@link ErrorCode#AI_SUGGESTION_UNAVAILABLE}(503),
 * 응답은 왔는데 쓸 문장이 없으면(안전 필터 · 인용 차단 등) {@link ErrorCode#AI_SUGGESTION_FAILED}(502).
 */
@Slf4j
@Component
public class GeminiClient {

    static final String BASE_URL = "https://generativelanguage.googleapis.com";

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    @Autowired
    public GeminiClient(
            RestClient.Builder builder,
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-2.5-flash}") String model
    ) {
        this(builder.baseUrl(BASE_URL).requestFactory(timeouts()).build(), apiKey, model);
    }

    /** 테스트에서 가짜 서버가 붙은 클라이언트를 넣기 위한 생성자 */
    GeminiClient(RestClient restClient, String apiKey, String model) {
        this.restClient = restClient;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = StringUtils.hasText(model) ? model.trim() : "gemini-2.5-flash";
    }

    private static JdkClientHttpRequestFactory timeouts() {
        JdkClientHttpRequestFactory factory =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }

    /** AI 기능을 쓸 수 있는지 (키가 설정돼 있는지) */
    public boolean isAvailable() {
        return StringUtils.hasText(apiKey);
    }

    /**
     * 지시문(system)과 사용자 입력(user)으로 글을 한 번 생성한다.
     *
     * @return 모델이 만든 글 (앞뒤 공백 제거, 비어 있지 않음)
     */
    public String generate(String systemInstruction, String userText, double temperature, int maxOutputTokens) {
        return call(requestBody(systemInstruction, userText, null, null, temperature, maxOutputTokens));
    }

    /**
     * 이미지(선택)와 함께 보내고 JSON 으로 답을 받는다. 모델이 {@code responseSchema} 모양을 따르도록 강제한다.
     *
     * @param image          표지 같은 참고 이미지. null 이면 글만 보낸다
     * @param responseSchema Gemini responseSchema (OpenAPI 부분집합: type · properties · enum · items · required)
     * @return 모델이 만든 JSON 문자열 (검증은 부르는 쪽에서)
     */
    public String generateJson(String systemInstruction, String userText, InlineImage image,
                               Map<String, Object> responseSchema, double temperature, int maxOutputTokens) {
        return call(requestBody(systemInstruction, userText, image, responseSchema, temperature, maxOutputTokens));
    }

    /** 요청에 함께 보내는 이미지 (base64 로 본문에 넣는다) */
    public record InlineImage(String mimeType, byte[] data) {
    }

    private String call(Map<String, Object> requestBody) {
        if (!isAvailable()) {
            throw new BusinessException(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        }

        JsonNode body;
        try {
            body = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpStatusCodeException e) {
            // 키 오류(400·403), 호출 한도(429), 서버 오류(5xx) 등 — 사용자에게는 '지금은 쓸 수 없음'
            log.warn("[Gemini] 호출 실패 - {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        } catch (RestClientException e) {
            log.warn("[Gemini] 호출 실패 - {}", e.getMessage());
            throw new BusinessException(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        }
        return extractText(body);
    }

    private Map<String, Object> requestBody(String systemInstruction, String userText, InlineImage image,
                                            Map<String, Object> responseSchema, double temperature, int maxOutputTokens) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", temperature);
        generationConfig.put("maxOutputTokens", maxOutputTokens);
        // 2.5 flash 계열은 '생각' 단계를 끌 수 있다: 짧은 답에는 필요 없고, 켜 두면 느려지고 토큰 한도를 생각에 써 버린다.
        // (pro 계열은 끌 수 없어서 값을 보내면 오류가 나므로 flash 일 때만 보낸다)
        if (model.contains("flash")) {
            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", 0));
        }
        if (responseSchema != null) {
            generationConfig.put("responseMimeType", "application/json");
            generationConfig.put("responseSchema", responseSchema);
        }

        List<Map<String, Object>> parts = new ArrayList<>();
        if (image != null) {
            parts.add(Map.of("inlineData", Map.of(
                    "mimeType", image.mimeType(),
                    "data", Base64.getEncoder().encodeToString(image.data()))));
        }
        parts.add(Map.of("text", userText));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))));
        body.put("contents", List.of(Map.of("role", "user", "parts", parts)));
        body.put("generationConfig", generationConfig);
        return body;
    }

    /** 첫 번째 후보의 글 조각을 이어 붙인다. 생각 조각(thought)은 건너뛴다 */
    private static String extractText(JsonNode body) {
        if (body == null) {
            log.warn("[Gemini] 빈 응답");
            throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
        }
        JsonNode candidate = body.path("candidates").path(0);
        StringBuilder text = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (part.path("thought").asBoolean(false)) continue;
            text.append(part.path("text").asText(""));
        }
        String result = text.toString().trim();
        if (result.isEmpty()) {
            // 프롬프트 차단(promptFeedback.blockReason) 또는 SAFETY · RECITATION 등으로 글이 없을 때
            log.warn("[Gemini] 생성된 글 없음 - finishReason={}, blockReason={}",
                    candidate.path("finishReason").asText("-"),
                    body.path("promptFeedback").path("blockReason").asText("-"));
            throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
        }
        return result;
    }
}
