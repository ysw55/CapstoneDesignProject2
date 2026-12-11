package com.bookcanvas;

import com.bookcanvas.domain.notification.NotificationService;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 인앱 알림 통합 테스트 (H2 전용 DB).
 * 활동 알림은 요청이 커밋된 뒤 만들어지므로 테스트 클래스에 @Transactional 을 붙이지 않는다.
 */
@SpringBootTest(properties = {
        "app.book-search.yes24-api-key=",
        "spring.datasource.url=jdbc:h2:mem:notification;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired NotificationService notificationService;

    private record Member(String token, long id, String name) {
    }

    private ResultActions call(HttpMethod method, String url, Object body, String token) throws Exception {
        var req = request(method, url);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mockMvc.perform(req);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Member signup() throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        JsonNode res = json(call(HttpMethod.POST, "/api/auth/signup",
                Map.of("email", id + "@noti.test", "password", "reading123", "username", "독자" + id), null)
                .andExpect(status().isCreated()));
        return new Member(res.get("accessToken").asText(), res.at("/user/userId").asLong(), "독자" + id);
    }

    private long post(Member writer) throws Exception {
        return json(call(HttpMethod.POST, "/api/quotes", Map.of("bookTitle", "어린 왕자", "author", "생텍쥐페리",
                "content", "가장 중요한 것은 눈에 보이지 않아.", "tagName", "위로가 필요할 때"), writer.token())
                .andExpect(status().isCreated())).get("quoteId").asLong();
    }

    private List<JsonNode> activity(Member m) throws Exception {
        List<JsonNode> out = new ArrayList<>();
        json(call(HttpMethod.GET, "/api/notifications", null, m.token()).andExpect(status().isOk()))
                .forEach(n -> { if (!"SYSTEM".equals(n.get("type").asText())) out.add(n); });
        return out;
    }

    private long unread(Member m) throws Exception {
        return json(call(HttpMethod.GET, "/api/notifications/unread-count", null, m.token())).get("unreadCount").asLong();
    }

    @Test
    @DisplayName("가입하면 환영 · 업데이트 공지 2건이 읽지 않은 상태로 와 있다")
    void welcome() throws Exception {
        Member me = signup();
        JsonNode list = json(call(HttpMethod.GET, "/api/notifications", null, me.token()));
        assertThat(list).hasSize(2);
        assertThat(list.findValuesAsText("type")).containsOnly("SYSTEM");
        assertThat(list.findValuesAsText("message")).anyMatch(m -> m.contains("AI 한 줄 작성과 완독 표지 테마"));
        assertThat(unread(me)).isEqualTo(2);
        // 다시 보내도 늘지 않는다
        notificationService.publish(NotificationService.CURRENT_UPDATE);
        assertThat(json(call(HttpMethod.GET, "/api/notifications", null, me.token()))).hasSize(2);
    }

    @Test
    @DisplayName("다른 사람의 좋아요 · 저장 · 댓글은 글쓴이에게 알림, 내 글에 내가 한 행동은 알림 없음")
    void activityNotifications() throws Exception {
        Member writer = signup();
        Member reader = signup();
        long quoteId = post(writer);

        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/like", null, writer.token()); // 본인
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/comments", Map.of("content", "내가 쓴 댓글"), writer.token());
        assertThat(activity(writer)).isEmpty();

        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/like", null, reader.token()).andExpect(status().isOk());
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/bookmark", null, reader.token()).andExpect(status().isOk());
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/comments",
                Map.of("content", "이 문장 덕분에\n오늘 하루를 버텼어요. 정말 고마워요. 내일도 다시 읽으러 올게요!"), reader.token())
                .andExpect(status().isCreated());

        List<JsonNode> list = activity(writer);
        assertThat(list).extracting(n -> n.get("type").asText()).containsExactly("COMMENT", "BOOKMARK", "LIKE"); // 최신순
        assertThat(list.get(2).get("message").asText()).isEqualTo(reader.name() + "님이 회원님의 문장에 좋아요를 눌렀어요.");
        assertThat(list.get(1).get("message").asText()).isEqualTo(reader.name() + "님이 회원님의 문장을 저장했어요.");
        assertThat(list.get(0).get("message").asText())
                .startsWith(reader.name() + "님이 댓글을 남겼어요: \"이 문장 덕분에 오늘 하루를")
                .endsWith("…\"");
        assertThat(list).allSatisfy(n -> {
            assertThat(n.get("targetQuoteId").asLong()).isEqualTo(quoteId);
            assertThat(n.get("actorName").asText()).isEqualTo(reader.name());
            assertThat(n.get("read").asBoolean()).isFalse();
        });
        assertThat(unread(writer)).isEqualTo(2 + 3);
        assertThat(activity(reader)).isEmpty();
    }

    @Test
    @DisplayName("좋아요를 눌렀다 취소했다 반복해도 알림은 하나 — 읽은 뒤 다시 눌러도 새로 쌓이지 않는다")
    void noDuplicates() throws Exception {
        Member writer = signup();
        Member reader = signup();
        long quoteId = post(writer);
        for (int i = 0; i < 3; i++) {
            call(HttpMethod.POST, "/api/quotes/" + quoteId + "/like", null, reader.token());
            call(HttpMethod.DELETE, "/api/quotes/" + quoteId + "/like", null, reader.token());
        }
        assertThat(activity(writer)).hasSize(1);

        call(HttpMethod.PUT, "/api/notifications/read-all", null, writer.token()).andExpect(jsonPath("$.unreadCount").value(0));
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/like", null, reader.token());
        assertThat(activity(writer)).hasSize(1);
        assertThat(unread(writer)).isZero();
    }

    @Test
    @DisplayName("커뮤니티 알림을 끄면 활동 알림이 오지 않고, 설정은 /me 에 저장돼 보인다. 차단한 사람의 행동도 알림 없음")
    void settingsAndBlock() throws Exception {
        Member writer = signup();
        Member reader = signup();
        long quoteId = post(writer);

        call(HttpMethod.PUT, "/api/auth/settings", Map.of("notificationEnabled", false), writer.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationEnabled").value(false))
                .andExpect(jsonPath("$.serviceNotificationEnabled").value(true));
        call(HttpMethod.GET, "/api/auth/me", null, writer.token()).andExpect(jsonPath("$.notificationEnabled").value(false));
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/like", null, reader.token());
        assertThat(activity(writer)).isEmpty();

        call(HttpMethod.PUT, "/api/auth/settings", Map.of("notificationEnabled", true), writer.token());
        call(HttpMethod.POST, "/api/users/" + reader.id() + "/block", null, writer.token()).andExpect(status().isNoContent());
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/bookmark", null, reader.token());
        assertThat(activity(writer)).isEmpty();
    }

    @Test
    @DisplayName("읽음 처리: 하나 · 전체, 남의 알림은 404")
    void markRead() throws Exception {
        Member me = signup();
        Member other = signup();
        JsonNode first = json(call(HttpMethod.GET, "/api/notifications", null, me.token())).get(0);
        long id = first.get("notificationId").asLong();

        call(HttpMethod.PUT, "/api/notifications/" + id + "/read", null, other.token())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
        call(HttpMethod.PUT, "/api/notifications/" + id + "/read", null, me.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        assertThat(unread(me)).isEqualTo(1);
        call(HttpMethod.PUT, "/api/notifications/read-all", null, me.token()).andExpect(status().isOk());
        assertThat(unread(me)).isZero();
        assertThat(unread(other)).isEqualTo(2);

        call(HttpMethod.GET, "/api/notifications", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("알림에서 글 열기: 글 하나 조회, 지워진 글은 404 (알림은 남는다)")
    void openTargetQuote() throws Exception {
        Member writer = signup();
        Member reader = signup();
        long quoteId = post(writer);
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/comments", Map.of("content", "좋아요"), reader.token());

        call(HttpMethod.GET, "/api/quotes/" + quoteId, null, writer.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quoteId").value(quoteId))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.commentCount").value(1));
        call(HttpMethod.GET, "/api/quotes/" + quoteId, null, null).andExpect(status().isOk());

        call(HttpMethod.DELETE, "/api/quotes/" + quoteId, null, writer.token()).andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/quotes/" + quoteId, null, writer.token()).andExpect(status().isNotFound());
        assertThat(activity(writer)).hasSize(1);
    }

    @Test
    @DisplayName("회원탈퇴하면 그 사람이 받은 알림 · 남긴 행동의 알림이 함께 지워진다")
    void withdraw() throws Exception {
        Member writer = signup();
        Member reader = signup();
        long quoteId = post(writer);
        call(HttpMethod.POST, "/api/quotes/" + quoteId + "/like", null, reader.token());
        assertThat(activity(writer)).hasSize(1);

        call(HttpMethod.POST, "/api/auth/withdraw", Map.of("password", "reading123"), reader.token())
                .andExpect(status().isNoContent());
        assertThat(activity(writer)).isEmpty();
    }
}
