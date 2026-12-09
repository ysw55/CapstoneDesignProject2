package com.bookcanvas.domain.booktheme;

/**
 * 책 완독 테마 응답
 *
 * @param themeId     프로필에 적용할 때 보내는 id ({@code PUT /api/auth/profile-skin} 의 bookThemeId)
 * @param aiGenerated false 면 기본 테마 — 곧 AI 테마로 바뀔 수 있다
 * @param spec        배너 · 테두리를 그리는 값
 */
public record BookThemeDto(
        Long themeId,
        String bookTitle,
        String author,
        String themeName,
        String mood,
        boolean aiGenerated,
        BookThemeSpec spec
) {
    public static BookThemeDto from(BookProfileTheme theme) {
        return new BookThemeDto(theme.getId(), theme.getBookTitle(), theme.getAuthor(), theme.getThemeName(),
                theme.getMood(), theme.isAiGenerated(), theme.getSpec());
    }
}
