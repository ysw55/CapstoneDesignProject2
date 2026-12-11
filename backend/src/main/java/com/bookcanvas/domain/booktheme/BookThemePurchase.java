package com.bookcanvas.domain.booktheme;

import com.bookcanvas.domain.book.entity.Book;
import com.bookcanvas.domain.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 상점에서 책 완독 테마를 산 기록 — 사람마다 책(책 키)마다 한 번.
 *
 * <p>테마 자체({@link BookProfileTheme})는 책마다 하나라 여러 사람이 함께 쓰고, 이 기록이 "누가 쓸 수 있는지"를 정한다.
 * 같은 책을 여러 번 완독 인증해도 책 키가 같으니 한 번만 사면 된다.
 */
@Entity
@Table(name = "book_theme_purchase",
        uniqueConstraints = @UniqueConstraint(name = "uk_book_theme_purchase", columnNames = {"user_id", "book_key"}),
        indexes = @Index(name = "idx_book_theme_purchase_key", columnList = "book_key"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookThemePurchase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "purchase_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** 산 책 — 처음 사는 책이면 이 책 정보(표지 등)로 테마를 만든다 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "book_key", nullable = false, length = 420)
    private String bookKey;

    /** 낸 포인트 (상점 개편 전부터 갖고 있던 테마를 옮겨 온 기록은 0) */
    @Column(nullable = false)
    private int price;

    @Column(name = "purchased_at", nullable = false)
    private LocalDateTime purchasedAt;

    public BookThemePurchase(User user, Book book, String bookKey, int price, LocalDateTime purchasedAt) {
        this.user = user;
        this.book = book;
        this.bookKey = bookKey;
        this.price = price;
        this.purchasedAt = purchasedAt;
    }
}
