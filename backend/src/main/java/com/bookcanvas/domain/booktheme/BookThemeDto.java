package com.bookcanvas.domain.booktheme;

/**
 * 책 완독 테마 응답
 *
 * @param themeId        프로필에 적용할 때 보내는 id ({@code PUT /api/auth/profile-skin} 의 bookThemeId)
 * @param aiGenerated    false 면 기본 테마 — 곧 AI 테마로 바뀔 수 있다
 * @param generating     AI 가 지금(또는 곧) 이 테마를 만드는 중 — 화면은 잠시 뒤 다시 불러온다
 * @param coverImageUrl  배너 · 테두리에 잘라 쓸 표지 (spec.art 가 있을 때만)
 * @param bannerImageUrl AI 가 표지 그림체로 이어 그린 배너 그림 (있으면 표지 대신 쓴다)
 * @param spec           배너 · 테두리를 그리는 값
 */
public record BookThemeDto(
        Long themeId,
        String bookTitle,
        String author,
        String themeName,
        String mood,
        boolean aiGenerated,
        boolean generating,
        String coverImageUrl,
        String bannerImageUrl,
        BookThemeSpec spec
) {
    public static BookThemeDto from(BookProfileTheme theme) {
        return from(theme, false);
    }

    public static BookThemeDto from(BookProfileTheme theme, boolean generating) {
        BookThemeSpec spec = theme.getSpec();
        String cover = spec.art() != null ? BookThemeGenerator.largeCoverUrl(theme.getCoverImageUrl()) : null;
        String banner = theme.getBannerImageAt() == null ? null
                : "/api/book-themes/" + theme.getId() + "/banner?v=" + theme.getBannerImageAt().toEpochSecond(java.time.ZoneOffset.UTC);
        return new BookThemeDto(theme.getId(), theme.getBookTitle(), theme.getAuthor(), theme.getThemeName(),
                theme.getMood(), theme.isAiGenerated(), generating, cover, banner, spec);
    }
}
