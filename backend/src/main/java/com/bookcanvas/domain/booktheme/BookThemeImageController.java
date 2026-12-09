package com.bookcanvas.domain.booktheme;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * {@code GET /api/book-themes/{themeId}/banner} — AI 배너 그림 (공개, &lt;img&gt; 로 부른다).
 * 주소에 버전(?v=)이 붙어 그림이 바뀌면 주소도 바뀌므로 오래 캐시해도 된다.
 */
@RestController
@RequiredArgsConstructor
public class BookThemeImageController {

    private final BookThemeImageRepository imageRepository;

    @GetMapping("/api/book-themes/{themeId}/banner")
    public ResponseEntity<byte[]> banner(@PathVariable Long themeId) {
        return imageRepository.findById(themeId)
                .map(img -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(img.getContentType()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                        .body(img.getData()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
