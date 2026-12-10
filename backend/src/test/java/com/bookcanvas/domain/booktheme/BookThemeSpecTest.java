package com.bookcanvas.domain.booktheme;

import com.bookcanvas.domain.booktheme.BookThemeGenerator.BookSnapshot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AI 테마 응답 검증 · 기본 테마 · 책 키 */
class BookThemeSpecTest {

    @Test
    @DisplayName("AI 응답을 검증해 스펙으로: 색은 #RRGGBB 대문자, 글자색은 배경 밝기로 서버가 정한다")
    void parsesValidJson() {
        BookThemeSpec.Parsed p = BookThemeSpec.fromAiJson("""
                {"themeName":"코스모스","mood":"별빛 가득한 밤 같아요","backgroundColors":["#0b1a3a","27346B"],
                 "gradientAngle":160,"motif":"stars","motifColor":"#ffffff","motifOpacity":0.4,
                 "borderColors":["#E8C766","#6C63B5"],"borderStyle":"GRADIENT","ornament":"STAR",
                 "ornamentColor":"#E8C766","accentColor":"#e8c766"}""");

        assertThat(p.themeName()).isEqualTo("코스모스");
        assertThat(p.spec().background().colors()).containsExactly("#0B1A3A", "#27346B");
        assertThat(p.spec().background().angle()).isEqualTo(160);
        assertThat(p.spec().motif().type()).isEqualTo("STARS");
        assertThat(p.spec().border().style()).isEqualTo("GRADIENT");
        assertThat(p.spec().accentColor()).isEqualTo("#E8C766");
        assertThat(p.spec().textColor()).isEqualTo(BookThemeSpec.LIGHT_TEXT); // 어두운 배경 → 흰 글자
    }

    @Test
    @DisplayName("고칠 수 있는 값은 기본값으로: 목록 밖 이름, 범위 밖 숫자, 잘못된 색, 마크업 문자")
    void repairsValues() {
        BookThemeSpec.Parsed p = BookThemeSpec.fromAiJson("""
                {"themeName":"<script>바다</script>\\n","backgroundColors":["#FFFFFF","#F0F0F0","red","#EEEEEE","#DDDDDD"],
                 "gradientAngle":-30,"motif":"DRAGON","motifOpacity":5,"borderColors":["nope"],
                 "borderStyle":"GRADIENT","ornament":"SKULL","accentColor":"blue"}""");

        assertThat(p.themeName()).doesNotContain("<", ">").contains("바다");
        assertThat(p.spec().background().colors()).containsExactly("#FFFFFF", "#F0F0F0", "#EEEEEE"); // 최대 3개
        assertThat(p.spec().background().angle()).isEqualTo(330);
        assertThat(p.spec().motif().type()).isEqualTo("CLOUDS");
        assertThat(p.spec().motif().opacity()).isEqualTo(0.6);
        assertThat(p.spec().accentColor()).isEqualTo("#EEEEEE"); // 잘못된 포인트 색 → 마지막 배경색
        assertThat(p.spec().border().colors()).containsExactly("#EEEEEE");
        assertThat(p.spec().border().style()).isEqualTo("SOLID"); // 색 1개면 그라데이션 불가
        assertThat(p.spec().border().ornament()).isEqualTo("NONE");
        assertThat(p.spec().textColor()).isEqualTo(BookThemeSpec.DARK_TEXT); // 밝은 배경 → 진한 글자
    }

    @Test
    @DisplayName("이름이 없거나 배경색이 하나도 없거나 JSON 이 아니면 쓸 수 없는 응답")
    void rejectsUnusable() {
        assertThatThrownBy(() -> BookThemeSpec.fromAiJson("{\"themeName\":\"\",\"backgroundColors\":[\"#000000\",\"#111111\"]}"))
                .isInstanceOf(BookThemeSpec.InvalidThemeException.class);
        assertThatThrownBy(() -> BookThemeSpec.fromAiJson("{\"themeName\":\"밤\",\"backgroundColors\":[\"blue\"]}"))
                .isInstanceOf(BookThemeSpec.InvalidThemeException.class);
        assertThatThrownBy(() -> BookThemeSpec.fromAiJson("배너는 파란색이에요"))
                .isInstanceOf(BookThemeSpec.InvalidThemeException.class);
    }

    @Test
    @DisplayName("배경색이 하나뿐이면 다시 묻지 않고 테두리 색, 없으면 같은 색을 어둡게 해 두 번째 색을 채운다")
    void fillsMissingBackgroundColor() {
        var withBorder = BookThemeSpec.fromAiJson(
                "{\"themeName\":\"밤\",\"backgroundColors\":[\"#203040\"],\"borderColors\":[\"#E8C766\"]}").spec();
        assertThat(withBorder.background().colors()).containsExactly("#203040", "#E8C766");
        var alone = BookThemeSpec.fromAiJson("{\"themeName\":\"밤\",\"backgroundColors\":[\"#C08040\"]}").spec();
        assertThat(alone.background().colors()).containsExactly("#C08040", "#6A4623");
    }

    @Test
    @DisplayName("표지를 보고 만든 테마: 잘라 쓸 위치는 0~1 로 맞추고, 표지가 없으면 버린다. 제목 글꼴 · 색")
    void artCrops() {
        String json = """
                {"themeName":"은하수","backgroundColors":["#0B0A12","#E8D8BA"],
                 "bannerCrop":{"centerX":0.5,"centerY":1.4,"widthFraction":0.2},
                 "ringCrop":{"centerX":-1,"centerY":0.63,"widthFraction":0.45},
                 "titleFont":"sans","titleColor":"#ffffff","ornament":"PLANET"}""";
        BookThemeSpec withCover = BookThemeSpec.fromAiJson(json, 1.4963).spec();
        assertThat(withCover.art().coverAspect()).isEqualTo(1.496);
        assertThat(withCover.art().banner()).isEqualTo(new BookThemeSpec.Crop(0.5, 1.0, 0.45));
        assertThat(withCover.art().ring()).isEqualTo(new BookThemeSpec.Crop(0.0, 0.63, 0.45));
        assertThat(withCover.title()).isEqualTo(new BookThemeSpec.Title("SANS", "#FFFFFF"));
        assertThat(withCover.border().ornament()).isEqualTo("PLANET");
        assertThat(BookThemeSpec.fromJson(withCover.toJson())).isEqualTo(withCover);

        assertThat(BookThemeSpec.fromAiJson(json, null).spec().art()).isNull();
        assertThat(BookThemeGenerator.largeCoverUrl("https://image.yes24.com/goods/2312211/L"))
                .isEqualTo("https://image.yes24.com/goods/2312211/XL");
    }

    @Test
    @DisplayName("저장(JSON) 후 다시 읽어도 같은 스펙")
    void roundTrip() {
        BookThemeSpec spec = BookThemeSpec.fromAiJson(
                "{\"themeName\":\"숲\",\"backgroundColors\":[\"#1F3B2D\",\"#A7C4A0\"],\"motif\":\"LEAVES\"}").spec();
        assertThat(BookThemeSpec.fromJson(spec.toJson())).isEqualTo(spec);
    }

    @Test
    @DisplayName("기본 테마: 제목 키워드로 분위기, 표지 대표 색이 있으면 배경에 사용")
    void fallback() {
        BookThemeGenerator generator = new BookThemeGenerator(null);
        BookThemeSpec.Parsed sea = generator.fallback(new BookSnapshot(1L, "title:노인과바다|헤밍웨이", "노인과 바다", "헤밍웨이", null, List.of()));
        assertThat(sea.themeName()).isEqualTo("노을 바다");
        assertThat(sea.spec().motif().type()).isEqualTo("WAVES");

        BookThemeSpec.Parsed withCover = generator.fallback(new BookSnapshot(2L, "isbn:9788937460449", "데미안", "헤르만 헤세", null,
                List.of("#123456", "#ABCDEF", "#654321")));
        assertThat(withCover.spec().background().colors()).containsExactly("#123456", "#ABCDEF", "#654321");
        assertThat(withCover.spec().motif().type()).isEqualTo("MOON");
    }

    @Test
    @DisplayName("책 키: ISBN 이 있으면 ISBN, 없으면 공백 · 기호 · 대소문자를 무시한 제목 + 저자")
    void bookKey() {
        assertThat(BookKey.of("978-89-374-6044-9", "데미안", "헤르만 헤세")).isEqualTo("isbn:9788937460449");
        assertThat(BookKey.of(null, "총, 균, 쇠", "재레드 다이아몬드")).isEqualTo("title:총균쇠|재레드다이아몬드");
        assertThat(BookKey.of(" ", "Harry  Potter!", "J.K. Rowling"))
                .isEqualTo(BookKey.of(null, "harry potter", "JK Rowling"));
        assertThat(BookKey.of("123", "데미안", "헤르만 헤세")).startsWith("title:"); // 잘못된 ISBN 은 무시
    }
}
