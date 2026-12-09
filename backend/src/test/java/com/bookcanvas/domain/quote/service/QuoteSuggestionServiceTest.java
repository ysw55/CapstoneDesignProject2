package com.bookcanvas.domain.quote.service;

import com.bookcanvas.domain.quote.dto.QuoteSuggestionRequestDto;
import com.bookcanvas.domain.tag.entity.Tag;
import com.bookcanvas.domain.tag.repository.TagRepository;
import com.bookcanvas.global.ai.GeminiClient;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/** 'AI 작성' 서비스: 프롬프트 · 결과 다듬기 · 태그 확인 · 호출 제한 (Gemini 는 가짜) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class QuoteSuggestionServiceTest {

    private static final String TAG = "위로가 필요할 때";

    @Mock GeminiClient geminiClient;
    @Mock TagRepository tagRepository;

    /** 테스트가 직접 앞으로 돌리는 시계 */
    private Instant now = Instant.parse("2026-12-09T12:00:00Z");
    private QuoteSuggestionService service;

    @BeforeEach
    void setUp() {
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now; }
        };
        service = new QuoteSuggestionService(geminiClient, tagRepository, clock);
        given(tagRepository.findByName(TAG)).willReturn(Optional.of(new Tag(TAG, null)));
        given(geminiClient.isAvailable()).willReturn(true);
        given(geminiClient.generate(anyString(), anyString(), anyDouble(), anyInt())).willReturn("마음이 무너진 날, 조용히 곁을 지켜 주는 책이에요.");
    }

    private static QuoteSuggestionRequestDto request(String author) {
        return new QuoteSuggestionRequestDto("  데미안 ", author, TAG);
    }

    @Test
    @DisplayName("책 · 저자 · 상황을 입력으로, 저작권 · 형식 규칙을 지시문으로 보내고 결과를 돌려준다")
    void suggest() {
        assertThat(service.suggest(1L, request("헤르만 헤세")).suggestion())
                .isEqualTo("마음이 무너진 날, 조용히 곁을 지켜 주는 책이에요.");

        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        then(geminiClient).should().generate(system.capture(), user.capture(), anyDouble(), anyInt());
        assertThat(user.getValue()).isEqualTo("책 제목: 데미안\n저자: 헤르만 헤세\n읽으면 좋은 순간: " + TAG);
        assertThat(system.getValue()).contains("인용하거나", "따옴표", "1~2문장", "지어내지");
    }

    @Test
    @DisplayName("저자를 모르면 '(알 수 없음)' 으로 보낸다")
    void withoutAuthor() {
        service.suggest(1L, request(" "));

        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        then(geminiClient).should().generate(anyString(), user.capture(), anyDouble(), anyInt());
        assertThat(user.getValue()).contains("저자: (알 수 없음)");
    }

    @Test
    @DisplayName("없는 상황 태그면 400 INVALID_TAG, Gemini 는 부르지 않는다")
    void invalidTag() {
        assertThatThrownBy(() -> service.suggest(1L, new QuoteSuggestionRequestDto("데미안", null, "없는 태그")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TAG);
        then(geminiClient).should(never()).generate(anyString(), anyString(), anyDouble(), anyInt());
    }

    @Test
    @DisplayName("키가 없으면 503 이고 호출 횟수에도 세지 않는다")
    void unavailable() {
        given(geminiClient.isAvailable()).willReturn(false);
        for (int i = 0; i < QuoteSuggestionService.LIMIT_PER_MINUTE + 1; i++) {
            assertThatThrownBy(() -> service.suggest(1L, request(null)))
                    .extracting("errorCode").isEqualTo(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        }
        given(geminiClient.isAvailable()).willReturn(true);
        assertThat(service.suggest(1L, request(null)).suggestion()).isNotBlank();
    }

    @Test
    @DisplayName("한 사용자는 1분에 10번까지 — 넘으면 429, 1분이 지나면 다시 가능, 다른 사용자는 따로 센다")
    void rateLimit() {
        for (int i = 0; i < QuoteSuggestionService.LIMIT_PER_MINUTE; i++) {
            service.suggest(1L, request(null));
            now = now.plusSeconds(1);
        }
        assertThatThrownBy(() -> service.suggest(1L, request(null)))
                .extracting("errorCode").isEqualTo(ErrorCode.AI_SUGGESTION_TOO_MANY);
        assertThat(service.suggest(2L, request(null)).suggestion()).isNotBlank();

        now = now.plus(Duration.ofMinutes(1));
        assertThat(service.suggest(1L, request(null)).suggestion()).isNotBlank();
    }

    @Test
    @DisplayName("다듬은 결과가 비면 502")
    void emptyAfterClean() {
        given(geminiClient.generate(anyString(), anyString(), anyDouble(), anyInt())).willReturn("“ ”");
        assertThatThrownBy(() -> service.suggest(1L, request(null)))
                .extracting("errorCode").isEqualTo(ErrorCode.AI_SUGGESTION_FAILED);
    }

    @Test
    @DisplayName("응답 다듬기: 감싼 따옴표 · 머리말 · 마크다운 · 줄바꿈 제거, 문장 안의 『책 제목』 은 유지, 300자로 자르기")
    void clean() {
        assertThat(QuoteSuggestionService.clean("“지친 날엔 이 책에 기대어 쉬어 가요.”")).isEqualTo("지친 날엔 이 책에 기대어 쉬어 가요.");
        assertThat(QuoteSuggestionService.clean("추천 문구: \"천천히 읽어도 괜찮아요.\"")).isEqualTo("천천히 읽어도 괜찮아요.");
        assertThat(QuoteSuggestionService.clean("**한 줄 코멘트** - 다시 걸어갈 힘을 줘요.")).isEqualTo("다시 걸어갈 힘을 줘요.");
        assertThat(QuoteSuggestionService.clean("마음이 흔들릴 때\n\n- 곁에 두고 싶은 책이에요."))
                .isEqualTo("마음이 흔들릴 때 곁에 두고 싶은 책이에요.");
        assertThat(QuoteSuggestionService.clean("『데미안』을 덮고 나면, 나를 믿게 돼요. 『데미안』"))
                .isEqualTo("『데미안』을 덮고 나면, 나를 믿게 돼요. 『데미안』");
        assertThat(QuoteSuggestionService.clean("가".repeat(400))).hasSize(QuoteSuggestionService.MAX_LENGTH);
        assertThat(QuoteSuggestionService.clean(null)).isEmpty();
    }
}
