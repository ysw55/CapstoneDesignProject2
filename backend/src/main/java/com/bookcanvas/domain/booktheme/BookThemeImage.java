package com.bookcanvas.domain.booktheme;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 책 완독 테마의 AI 배너 그림 (JPEG). 테마 목록을 읽을 때 큰 바이트가 함께 읽히지 않도록 테이블을 따로 둔다.
 */
@Entity
@Table(name = "book_theme_image")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookThemeImage {

    /** = book_profile_theme.book_theme_id */
    @Id
    @Column(name = "book_theme_id")
    private Long themeId;

    @Column(name = "content_type", nullable = false, length = 50)
    private String contentType;

    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] data;

    BookThemeImage(Long themeId, String contentType, byte[] data) {
        this.themeId = themeId;
        this.contentType = contentType;
        this.data = data;
    }

    void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
    }
}
