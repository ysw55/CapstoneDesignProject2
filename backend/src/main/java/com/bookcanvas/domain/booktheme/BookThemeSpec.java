package com.bookcanvas.domain.booktheme;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 책 완독 테마의 화면 스펙 — 프론트가 이 값으로 배너 SVG 와 아바타 테두리를 직접 그린다.
 *
 * <p>AI 에게 SVG 문자열을 받지 않는 이유: 받은 마크업을 그대로 화면에 넣으면 스크립트가 끼어들 수 있다(XSS).
 * 그래서 색 · 각도 · 정해진 목록의 오브제/장식 이름만 받고, 여기서 형식과 범위를 검증한다.
 *
 * @param background 배너 그라데이션 (색 2~3개, 각도)
 * @param motif      배너 위에 은은하게 깔리는 오브제 ({@link #MOTIFS} 중 하나)
 * @param border     아바타 테두리 (색 1~3개, 스타일, 위쪽 장식)
 * @param accentColor 포인트 색
 * @param textColor   배너 위 글자 색 — AI 값을 믿지 않고 배경 밝기로 서버가 정한다 (가독성 보장)
 */
public record BookThemeSpec(Background background, Motif motif, Border border, String accentColor, String textColor) {

    public record Background(List<String> colors, int angle) {
    }

    public record Motif(String type, String color, double opacity) {
    }

    public record Border(List<String> colors, String style, String ornament, String ornamentColor) {
    }

    /** 배너 오브제 — 프론트 BookThemeBanner 의 그리기 함수와 이름을 맞춘다 */
    public static final List<String> MOTIFS =
            List.of("STARS", "MOON", "CLOUDS", "WAVES", "MOUNTAINS", "LEAVES", "PETALS", "BUBBLES", "SNOW", "SUN");
    /** 아바타 테두리 위쪽 장식 — 프론트 ProfileAvatar 와 이름을 맞춘다 */
    public static final List<String> ORNAMENTS = List.of("NONE", "STAR", "MOON", "LEAF", "HEART", "SPARKLE", "DROP");
    public static final List<String> BORDER_STYLES = List.of("SOLID", "GRADIENT", "DOUBLE");

    static final String DARK_TEXT = "#1A1A1A";
    static final String LIGHT_TEXT = "#FFFFFF";

    private static final Pattern HEX = Pattern.compile("^#?([0-9A-Fa-f]{6})$");
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 검증을 통과한 AI 결과 (이름 · 설명 · 스펙) */
    public record Parsed(String themeName, String mood, BookThemeSpec spec) {
    }

    /** AI 응답이 쓸 수 없는 모양일 때 — 부르는 쪽에서 기본 테마로 대신한다 */
    public static class InvalidThemeException extends RuntimeException {
        public InvalidThemeException(String message) {
            super(message);
        }
    }

    /**
     * Gemini 가 준 JSON 을 검증해 스펙으로 바꾼다.
     * 고칠 수 있는 값(범위 밖 숫자, 목록에 없는 이름)은 기본값으로 맞추고, 핵심 값(이름, 배경색 2개)이 없으면 예외.
     */
    public static Parsed fromAiJson(String json) {
        JsonNode n;
        try {
            n = JSON.readTree(json);
        } catch (JsonProcessingException e) {
            throw new InvalidThemeException("JSON 이 아님: " + e.getOriginalMessage());
        }

        String themeName = cleanText(n.path("themeName").asText(""), 12);
        if (themeName.isEmpty()) throw new InvalidThemeException("themeName 없음");
        String mood = cleanText(n.path("mood").asText(""), 60);

        List<String> bg = hexList(n.path("backgroundColors"), 3);
        if (bg.size() < 2) throw new InvalidThemeException("배경색이 2개보다 적음");
        int angle = Math.floorMod(n.path("gradientAngle").asInt(135), 360);

        String accent = hexOr(n.path("accentColor").asText(""), bg.get(bg.size() - 1));
        String motifType = oneOf(n.path("motif").asText(""), MOTIFS, "CLOUDS");
        String motifColor = hexOr(n.path("motifColor").asText(""), accent);
        double opacity = clamp(n.path("motifOpacity").asDouble(0.3), 0.12, 0.6);

        List<String> borderColors = hexList(n.path("borderColors"), 3);
        if (borderColors.isEmpty()) borderColors = List.of(accent);
        String style = oneOf(n.path("borderStyle").asText(""), BORDER_STYLES, borderColors.size() > 1 ? "GRADIENT" : "SOLID");
        if (style.equals("GRADIENT") && borderColors.size() < 2) style = "SOLID";
        String ornament = oneOf(n.path("ornament").asText(""), ORNAMENTS, "NONE");
        String ornamentColor = hexOr(n.path("ornamentColor").asText(""), accent);

        BookThemeSpec spec = new BookThemeSpec(
                new Background(bg, angle),
                new Motif(motifType, motifColor, opacity),
                new Border(borderColors, style, ornament, ornamentColor),
                accent,
                textColorFor(bg));
        return new Parsed(themeName, mood, spec);
    }

    public String toJson() {
        try {
            return JSON.writeValueAsString(this);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static BookThemeSpec fromJson(String json) {
        try {
            return JSON.readValue(json, BookThemeSpec.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("저장된 테마 스펙을 읽지 못했어요: " + e.getOriginalMessage(), e);
        }
    }

    /** 배경색 평균 밝기(상대 휘도)가 밝으면 진한 글자, 어두우면 흰 글자 */
    static String textColorFor(List<String> colors) {
        double sum = 0;
        for (String c : colors) sum += luminance(c);
        return sum / colors.size() > 0.45 ? DARK_TEXT : LIGHT_TEXT;
    }

    static double luminance(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return 0.2126 * channel((rgb >> 16) & 0xFF) + 0.7152 * channel((rgb >> 8) & 0xFF) + 0.0722 * channel(rgb & 0xFF);
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** '#abc123' → '#ABC123', 형식이 아니면 null */
    static String hex(String s) {
        if (s == null) return null;
        var m = HEX.matcher(s.trim());
        return m.matches() ? "#" + m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    private static String hexOr(String s, String fallback) {
        String h = hex(s);
        return h != null ? h : fallback;
    }

    private static List<String> hexList(JsonNode arr, int max) {
        List<String> out = new ArrayList<>();
        for (JsonNode c : arr) {
            String h = hex(c.asText(""));
            if (h != null && out.size() < max) out.add(h);
        }
        return out;
    }

    private static String oneOf(String value, List<String> allowed, String fallback) {
        String v = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return allowed.contains(v) ? v : fallback;
    }

    private static double clamp(double v, double min, double max) {
        return Double.isNaN(v) ? min : Math.max(min, Math.min(max, v));
    }

    /** 줄바꿈 · 따옴표 · 꺾쇠를 지우고 길이 제한 */
    private static String cleanText(String s, int max) {
        String t = s.replaceAll("[\\r\\n\\t\"'“”‘’<>]", " ").replaceAll("\\s+", " ").strip();
        return t.length() > max ? t.substring(0, max).strip() : t;
    }
}
