package com.bookcanvas.domain.book.controller;

import com.bookcanvas.domain.book.dto.BookCompletionRequestDto;
import com.bookcanvas.domain.book.dto.BookCompletionResponseDto;
import com.bookcanvas.domain.book.dto.ShelfBookRequestDto;
import com.bookcanvas.domain.book.dto.ShelfBookResponseDto;
import com.bookcanvas.domain.book.dto.ShelfMoveRequestDto;
import com.bookcanvas.domain.book.dto.ShelfOrderRequestDto;
import com.bookcanvas.domain.book.dto.Yes24LinkResultDto;
import com.bookcanvas.domain.book.service.BookCompletionService;
import com.bookcanvas.domain.book.service.BookShelfService;
import com.bookcanvas.domain.book.service.BookYes24LinkService;
import com.bookcanvas.domain.book.service.BookshelvesService;
import com.bookcanvas.domain.booktheme.BookThemeService;
import com.bookcanvas.global.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 도서 · 내 책장 API (모두 JWT 필수)
 *
 * <p><b>Base URL:</b> {@code /api/books}
 * <ul>
 *   <li>{@code GET    /completions}       내 책장(완독 기록) 전체 — {@code certified} 로 ✓ 배지 표시</li>
 *   <li>{@code POST   /completions}       책장에 추가 (독후감 없이, 보상 없음)</li>
 *   <li>{@code POST   /completions/link-yes24}   기존 책을 예스24 책 정보(표지·책등·링크)로 한꺼번에 연결</li>
 *   <li>{@code PUT    /completions/{id}/shelf}   다른 책장으로 옮기기</li>
 *   <li>{@code POST   /completions/{id}/archive} 보관함으로 옮기기 (인증한 책도 가능)</li>
 *   <li>{@code DELETE /completions/{id}/archive?shelfId=} 보관함에서 책장으로 꺼내기 (shelfId 를 비우면 원래 책장)</li>
 *   <li>{@code PUT    /completions/order} 책장 순서 저장 (모든 책의 id 를 원하는 순서대로)</li>
 *   <li>{@code PUT    /completions/{id}}  책 정보 수정 (인증한 책은 표지 색만)</li>
 *   <li>{@code DELETE /completions/{id}}  책장에서 삭제 (인증한 책은 불가)</li>
 *   <li>{@code POST   /completion}        완독 인증 (독후감 200자 이상, 보상 지급)</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookCompletionService bookCompletionService;
    private final BookShelfService bookShelfService;
    private final BookshelvesService bookshelvesService;
    private final BookYes24LinkService bookYes24LinkService;
    private final BookThemeService bookThemeService;

    @GetMapping("/completions")
    public ResponseEntity<List<ShelfBookResponseDto>> getMyShelf(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(bookShelfService.getMyShelf(authUser.userId()));
    }

    @PostMapping("/completions")
    public ResponseEntity<ShelfBookResponseDto> addToShelf(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody ShelfBookRequestDto request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookShelfService.addBook(authUser.userId(), request));
    }

    @PostMapping("/completions/link-yes24")
    public ResponseEntity<Yes24LinkResultDto> linkYes24(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(bookYes24LinkService.linkMyBooks(authUser.userId()));
    }

    @PutMapping("/completions/order")
    public ResponseEntity<Void> reorderShelf(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody ShelfOrderRequestDto request
    ) {
        bookShelfService.reorder(authUser.userId(), request.shelfId(), request.completionIds());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/completions/{completionId}")
    public ResponseEntity<ShelfBookResponseDto> updateShelfBook(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long completionId,
            @Valid @RequestBody ShelfBookRequestDto request
    ) {
        return ResponseEntity.ok(bookShelfService.updateBook(authUser.userId(), completionId, request));
    }

    @PutMapping("/completions/{completionId}/shelf")
    public ResponseEntity<ShelfBookResponseDto> moveToShelf(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long completionId,
            @Valid @RequestBody ShelfMoveRequestDto request
    ) {
        return ResponseEntity.ok(bookshelvesService.moveBook(authUser.userId(), completionId, request.shelfId()));
    }

    @PostMapping("/completions/{completionId}/archive")
    public ResponseEntity<ShelfBookResponseDto> archive(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long completionId
    ) {
        return ResponseEntity.ok(bookShelfService.archiveBook(authUser.userId(), completionId));
    }

    @DeleteMapping("/completions/{completionId}/archive")
    public ResponseEntity<ShelfBookResponseDto> unarchive(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long completionId,
            @RequestParam(required = false) Long shelfId
    ) {
        return ResponseEntity.ok(bookShelfService.unarchiveBook(authUser.userId(), completionId, shelfId));
    }

    @DeleteMapping("/completions/{completionId}")
    public ResponseEntity<Void> deleteShelfBook(
            @AuthenticationPrincipal AuthUser authUser,
            @PathVariable Long completionId
    ) {
        bookShelfService.deleteBook(authUser.userId(), completionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 완독 인증
     *
     * <p><b>요청:</b>
     * <pre>{@code
     * POST /api/books/completion
     * Authorization: Bearer <token>
     * {
     *   "title": "데미안",
     *   "author": "헤르만 헤세",
     *   "completedAt": "2026-10-20",
     *   "reviewText": "200자 이상의 독후감..."
     * }
     * }</pre>
     *
     * <p><b>응답:</b> 201 Created + {@link BookCompletionResponseDto}
     * <ul>
     *   <li>400 INVALID_INPUT / REVIEW_TOO_SHORT — 독후감 200자 미만 등</li>
     *   <li>401 UNAUTHORIZED / EXPIRED_TOKEN — 토큰 없음·만료</li>
     *   <li>409 ALREADY_COMPLETED — 이미 인증한 책</li>
     * </ul>
     */
    @PostMapping("/completion")
    public ResponseEntity<BookCompletionResponseDto> certifyCompletion(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody BookCompletionRequestDto request
    ) {
        BookCompletionResponseDto response = bookCompletionService.certifyCompletion(authUser.userId(), request);
        // 인증 트랜잭션이 끝난 뒤 책 완독 테마를 찾거나 만든다 — AI 가 느리거나 실패해도 인증 결과에는 영향이 없다
        response = response.withUnlockedTheme(
                bookThemeService.unlockAfterCompletion(response.book().bookId()).orElse(null));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
