package com.bookcanvas.domain.booktheme;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 책 한 권의 프로필 테마 (책 표지 감성의 배너 + 아바타 테두리).
 *
 * <p>책마다 하나 — 누군가 처음 완독 인증할 때 만들고, 다른 사람이 같은 책을 인증하면 그대로 해금된다.
 * {@code book_key} unique 제약이 동시에 두 번 만들어지는 것을 막는 최종 방어선이다.
 *
 * <p>AI 생성이 실패하면 표지 색 · 제목 키워드로 만든 기본 테마를 {@code aiGenerated=false} 로 저장하고,
 * 나중에(같은 책 재인증 · 백그라운드 재시도) AI 테마로 바꾼다. 재시도는 {@code aiAttempts} 로 횟수를 제한한다.
 */
@Entity
@Table(name = "book_profile_theme",
        uniqueConstraints = @UniqueConstraint(name = "uk_book_theme_key", columnNames = "book_key"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class BookProfileTheme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "book_theme_id")
    private Long id;

    /** {@link BookKey} — isbn:... 또는 title:...|... */
    @Column(name = "book_key", nullable = false, length = 420)
    private String bookKey;

    @Column(name = "book_title", nullable = false, length = 300)
    private String bookTitle;

    @Column(nullable = false, length = 200)
    private String author;

    @Column(name = "cover_image_url", length = 500)
    private String coverImageUrl;

    /** 짧은 테마 이름 (예: 수족관, 코스모스) */
    @Column(name = "theme_name", nullable = false, length = 30)
    private String themeName;

    /** 테마 분위기 한 문장 */
    @Column(length = 100)
    private String mood;

    /** {@link BookThemeSpec} JSON — 배너 그라데이션 · 오브제 · 테두리 */
    @Column(name = "spec_json", nullable = false, columnDefinition = "TEXT")
    private String specJson;

    @Column(name = "accent_color", nullable = false, length = 7)
    private String accentColor;

    @Column(name = "text_color", nullable = false, length = 7)
    private String textColor;

    /** AI 로 만든 테마인지 (false = 기본 테마, 나중에 AI 로 바꿀 대상) */
    @ColumnDefault("false")
    @Column(name = "ai_generated", nullable = false)
    private boolean aiGenerated;

    /** AI 생성을 시도한 횟수 (실패 포함) */
    @ColumnDefault("0")
    @Column(name = "ai_attempts", nullable = false)
    private int aiAttempts;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    /** AI 배너 그림(표지 그림체를 이어 그린 그림)을 만든 때 — null 이면 그림 없음. 주소의 버전(캐시 무효화)으로도 쓴다 */
    @Column(name = "banner_image_at")
    private LocalDateTime bannerImageAt;

    /** 배너 그림 생성 시도 횟수 (한도 초과는 세지 않음) */
    @ColumnDefault("0")
    @Column(name = "image_attempts", nullable = false)
    private int imageAttempts;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    static BookProfileTheme create(String bookKey, String bookTitle, String author, String coverImageUrl,
                                   String themeName, String mood, BookThemeSpec spec, boolean aiGenerated,
                                   int aiAttempts, LocalDateTime lastAttemptAt) {
        BookProfileTheme t = new BookProfileTheme();
        t.bookKey = bookKey;
        t.bookTitle = bookTitle;
        t.author = author;
        t.coverImageUrl = coverImageUrl;
        t.aiGenerated = aiGenerated;
        t.aiAttempts = aiAttempts;
        t.lastAttemptAt = lastAttemptAt;
        t.applyDesign(themeName, mood, spec);
        return t;
    }

    /** AI 테마로 바꾼다 */
    void upgradeToAi(String themeName, String mood, BookThemeSpec spec, LocalDateTime now) {
        applyDesign(themeName, mood, spec);
        this.aiGenerated = true;
        this.aiAttempts++;
        this.lastAttemptAt = now;
    }

    void bannerImageSaved(LocalDateTime now) {
        this.bannerImageAt = now;
        this.imageAttempts++;
    }

    void recordFailedImageAttempt() {
        this.imageAttempts++;
    }

    /** 표지가 나중에 연결됐으면(예스24 연결) 새 표지로 */
    void updateCover(String coverImageUrl) {
        if (coverImageUrl != null && !coverImageUrl.isBlank()) this.coverImageUrl = coverImageUrl;
    }

    void recordFailedAttempt(LocalDateTime now) {
        this.aiAttempts++;
        this.lastAttemptAt = now;
    }

    public BookThemeSpec getSpec() {
        return BookThemeSpec.fromJson(specJson);
    }

    private void applyDesign(String themeName, String mood, BookThemeSpec spec) {
        this.themeName = themeName;
        this.mood = mood;
        this.specJson = spec.toJson();
        this.accentColor = spec.accentColor();
        this.textColor = spec.textColor();
    }
}
