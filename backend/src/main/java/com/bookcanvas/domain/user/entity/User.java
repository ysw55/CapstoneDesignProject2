package com.bookcanvas.domain.user.entity;

import com.bookcanvas.domain.booktheme.BookProfileTheme;
import com.bookcanvas.domain.quote.entity.Quote;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 사용자 엔티티
 * - 프로필 스킨 보상을 위한 profileBackgroundColor, profileBorderColor 필드 포함 (Hex Code)
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    /** BCrypt 해시. 소셜(시연용) 계정은 사용하지 않는 무작위 값 */
    @Column(nullable = false)
    private String password;

    /** 가입 방식 — 소셜 계정은 비밀번호 변경 불가 */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'LOCAL'")
    @Column(nullable = false, length = 10)
    private AuthProvider provider = AuthProvider.LOCAL;

    @Column(length = 200)
    private String bio;

    /**
     * 프로필 배경 색상 (Hex Code, 예: "#FFFFFF")
     * 보상 시스템을 통해 획득 가능
     */
    @Column(name = "profile_background_color", length = 7)
    private String profileBackgroundColor;

    /**
     * 프로필 테두리 색상 (Hex Code, 예: "#000000")
     * 보상 시스템을 통해 획득 가능
     */
    @Column(name = "profile_border_color", length = 7)
    private String profileBorderColor;

    /**
     * 사용자가 직접 올린 프로필 사진 (data URL, 클라이언트에서 작게 줄인 JPEG). 없으면 null → 닉네임 첫 글자 아바타
     */
    @Column(name = "profile_image", columnDefinition = "LONGTEXT")
    private String profileImage;

    /** 프로필 테두리 장식 (상점에서 산 ShopItem 코드, 예: "GOLD_RING"). 없으면 null */
    @Column(name = "profile_frame", length = 30)
    private String profileFrame;

    /** 상점에서 구매한 상품 코드 목록 (쉼표 구분) */
    @Column(name = "owned_items", length = 500)
    private String ownedItems;

    /**
     * 적용 중인 책 완독 테마 (완독 인증한 책의 표지 감성 배너 + 아바타 테두리). 없으면 null.
     * 테두리 장식(profileFrame)과 함께 쓰지 않는다.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_book_theme_id", foreignKey = @ForeignKey(name = "fk_user_book_theme"))
    private BookProfileTheme profileBookTheme;

    /**
     * 완독 인증 등으로 쌓이는 보상 포인트.
     * {@code @ColumnDefault}: 이미 데이터가 있는 테이블에 컬럼을 추가해도 기존 행이 0 으로 채워짐
     */
    @ColumnDefault("0")
    @Column(name = "reward_point", nullable = false)
    private int rewardPoint = 0;

    /** 커뮤니티 알림: 내 글에 좋아요 · 저장 · 댓글이 달리면 알림 받기 (설정 화면 스위치) */
    @ColumnDefault("true")
    @Column(name = "notification_enabled", nullable = false)
    private boolean notificationEnabled = true;

    /** 서비스 알림: 공지 · 업데이트 받기 (중요 공지는 꺼도 받는다) */
    @ColumnDefault("true")
    @Column(name = "service_notification_enabled", nullable = false)
    private boolean serviceNotificationEnabled = true;

    // 사용자가 등록한 구절 목록 (양방향 관계, 읽기 전용 참조)
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Quote> quotes = new ArrayList<>();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    public User(String username, String email, String password, String bio,
                String profileBackgroundColor, String profileBorderColor, AuthProvider provider) {
        this.username = username;
        this.email = email;
        this.password = password;
        this.provider = provider == null ? AuthProvider.LOCAL : provider;
        this.bio = bio;
        this.profileBackgroundColor = profileBackgroundColor;
        this.profileBorderColor = profileBorderColor;
    }

    // === 비즈니스 메서드 ===

    public void updateProfile(String bio) {
        this.bio = bio;
    }

    /**
     * 비밀번호 변경 (이미 암호화된 값을 받는다)
     */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public boolean isSocialAccount() {
        return provider != AuthProvider.LOCAL;
    }

    /**
     * 보상으로 획득한 스킨을 프로필에 적용
     */
    public void applyProfileSkin(String backgroundColorHex, String borderColorHex) {
        this.profileBackgroundColor = backgroundColorHex;
        this.profileBorderColor = borderColorHex;
    }

    public void changeProfileBackgroundColor(String backgroundColorHex) {
        this.profileBackgroundColor = backgroundColorHex;
    }

    /** 프로필 사진 변경 (null 이면 삭제) */
    public void changeProfileImage(String dataUrl) {
        this.profileImage = dataUrl;
    }

    public java.util.List<String> getOwnedItemList() {
        return ownedItems == null || ownedItems.isBlank() ? java.util.List.of() : java.util.List.of(ownedItems.split(","));
    }

    public boolean owns(String itemCode) {
        return getOwnedItemList().contains(itemCode);
    }

    public void addOwnedItem(String itemCode) {
        this.ownedItems = ownedItems == null || ownedItems.isBlank() ? itemCode : ownedItems + "," + itemCode;
    }

    public void changeProfileFrame(String itemCode) {
        this.profileFrame = itemCode;
    }

    /** 책 완독 테마 적용 (null 이면 해제) — 완독 인증 여부는 호출하는 쪽에서 검증 */
    /** 알림 설정 — null 인 값은 그대로 둔다 */
    public void changeNotificationSettings(Boolean community, Boolean service) {
        if (community != null) this.notificationEnabled = community;
        if (service != null) this.serviceNotificationEnabled = service;
    }

    public void changeProfileBookTheme(BookProfileTheme theme) {
        this.profileBookTheme = theme;
    }

    /** 포인트 사용 (잔액 검증은 호출하는 쪽에서) */
    public void spendRewardPoint(int point) {
        if (point < 0 || point > rewardPoint) {
            throw new IllegalArgumentException("사용 포인트가 올바르지 않습니다.");
        }
        this.rewardPoint -= point;
    }

    /**
     * 보상 포인트 적립
     */
    public void addRewardPoint(int point) {
        if (point < 0) {
            throw new IllegalArgumentException("적립 포인트는 0 이상이어야 합니다.");
        }
        this.rewardPoint += point;
    }

    /**
     * 받았던 포인트 회수 (예: 좋아요 취소) — 이미 써 버렸으면 0 아래로는 내려가지 않는다
     */
    public void revokeRewardPoint(int point) {
        if (point < 0) {
            throw new IllegalArgumentException("회수 포인트는 0 이상이어야 합니다.");
        }
        this.rewardPoint = Math.max(0, this.rewardPoint - point);
    }
}
