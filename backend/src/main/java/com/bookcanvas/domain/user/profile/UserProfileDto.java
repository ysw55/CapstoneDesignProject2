package com.bookcanvas.domain.user.profile;

import com.bookcanvas.domain.book.dto.BookshelfResponseDto;
import com.bookcanvas.domain.book.dto.ShelfBookResponseDto;
import com.bookcanvas.domain.booktheme.BookThemeDto;

import java.util.List;

/** 다른 사람 프로필 응답 (이메일 · 독후감 같은 개인 기록은 내보내지 않는다) */
public final class UserProfileDto {

    private UserProfileDto() {
    }

    /**
     * 공개 프로필 카드
     *
     * @param nickname           화면에 보이는 이름 (User.username)
     * @param skin               적용 중인 배경색 · 테두리 · 사진 · 장식 · 책 완독 테마
     * @param bookCount          책장에 꽂힌 책 수 (보관함 제외)
     * @param certifiedBookCount 완독 인증한 책 수
     * @param quoteCount         커뮤니티에 남긴 공개 글 수
     * @param mine               보는 사람 자신의 프로필인지 (화면은 내 프로필 탭으로 보낸다)
     */
    public record Profile(
            Long userId,
            String nickname,
            String bio,
            Skin skin,
            long bookCount,
            long certifiedBookCount,
            long quoteCount,
            boolean mine
    ) {
    }

    public record Skin(String profileBackgroundColor, String profileBorderColor, String profileImage,
                       String profileFrame, BookThemeDto bookTheme) {
    }

    /**
     * 공개 책장 — 책장 목록(순서대로)과 꽂힌 책 (보관함에 넣은 책 제외, 책장 안 순서대로). 읽기 전용.
     * 책장이 정해지지 않은 책은 첫 번째 책장에 넣어 보여 준다.
     */
    public record Bookcase(List<BookshelfResponseDto> shelves, List<ShelfBookResponseDto> books) {
    }
}
