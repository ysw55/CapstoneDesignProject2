package com.bookcanvas.domain.user.dto;

import com.bookcanvas.domain.booktheme.BookThemeDto;

import com.bookcanvas.domain.user.entity.AuthProvider;
import com.bookcanvas.domain.user.entity.User;

/**
 * 로그인한 사용자 정보 (비밀번호 등 민감 정보 제외)
 *
 * @param provider           가입 방식 (LOCAL / KAKAO / GOOGLE) — 소셜 계정이면 비밀번호 변경 메뉴를 숨김
 * @param completedBookCount 완독 인증한 책 수
 */
public record UserResponseDto(
        Long userId,
        String email,
        String username,
        String bio,
        AuthProvider provider,
        String profileBackgroundColor,
        String profileBorderColor,
        String profileImage,
        String profileFrame,
        java.util.List<String> ownedItems,
        int rewardPoint,
        long completedBookCount,
        /** 적용 중인 책 완독 테마 (없으면 null) */
        BookThemeDto bookTheme,
        /** 커뮤니티 알림(내 글 활동) 받기 */
        boolean notificationEnabled,
        /** 서비스 알림(공지 · 업데이트) 받기 */
        boolean serviceNotificationEnabled
) {
    public static UserResponseDto of(User user, long completedBookCount) {
        return new UserResponseDto(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getBio(),
                user.getProvider(),
                user.getProfileBackgroundColor(),
                user.getProfileBorderColor(),
                user.getProfileImage(),
                user.getProfileFrame(),
                user.getOwnedItemList(),
                user.getRewardPoint(),
                completedBookCount,
                user.getProfileBookTheme() == null ? null : BookThemeDto.from(user.getProfileBookTheme()),
                user.isNotificationEnabled(),
                user.isServiceNotificationEnabled()
        );
    }
}
