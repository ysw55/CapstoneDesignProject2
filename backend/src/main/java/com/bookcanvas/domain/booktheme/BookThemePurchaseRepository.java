package com.bookcanvas.domain.booktheme;

import com.bookcanvas.domain.book.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface BookThemePurchaseRepository extends JpaRepository<BookThemePurchase, Long> {

    boolean existsByUserIdAndBookKey(Long userId, String bookKey);

    /** 내가 산 책 키들 */
    @Query("select p.bookKey from BookThemePurchase p where p.user.id = :userId")
    Set<String> findBookKeysByUserId(@Param("userId") Long userId);

    /** 누군가 산 책 전체 (테마가 없는 책에 기본 테마를 채울 때) */
    @Query("select distinct p.book from BookThemePurchase p")
    List<Book> findPurchasedBooks();
}
