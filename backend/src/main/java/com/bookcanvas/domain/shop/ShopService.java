package com.bookcanvas.domain.shop;

import com.bookcanvas.domain.book.entity.BookCompletion;
import com.bookcanvas.domain.book.repository.BookCompletionRepository;
import com.bookcanvas.domain.booktheme.BookKey;
import com.bookcanvas.domain.booktheme.BookProfileTheme;
import com.bookcanvas.domain.booktheme.BookProfileThemeRepository;
import com.bookcanvas.domain.booktheme.BookThemeDto;
import com.bookcanvas.domain.booktheme.BookThemePurchase;
import com.bookcanvas.domain.booktheme.BookThemePurchaseRepository;
import com.bookcanvas.domain.booktheme.BookThemeService;
import com.bookcanvas.domain.user.dto.UserResponseDto;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 상점 — 완독 인증한 책의 표지 프로필 테마를 포인트로 사고, 예전 테두리 장식도 판다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShopService {

    /** 책 완독 테마 가격 — 완독 인증 보상(+50P) 두 번, 또는 인증 보상 + 받은 좋아요로 한 권을 살 수 있게 */
    public static final int BOOK_THEME_PRICE = 100;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final UserRepository userRepository;
    private final BookCompletionRepository bookCompletionRepository;
    private final BookProfileThemeRepository themeRepository;
    private final BookThemePurchaseRepository purchaseRepository;
    private final BookThemeService bookThemeService;
    private final TransactionTemplate transactionTemplate;

    /**
     * 상점 목록: 내가 완독 인증한 책마다 테마 상품 하나 (최근 인증 순). 같은 책을 여러 번 인증했으면 한 번만.
     * 인증한 책이 없으면 빈 목록.
     */
    public List<ShopDto.BookThemeItem> getBookThemeItems(Long userId) {
        Map<String, BookCompletion> books = new LinkedHashMap<>();
        bookCompletionRepository.findCertifiedWithBookByUserId(userId)
                .forEach(c -> books.putIfAbsent(BookKey.of(c.getBook()), c));
        if (books.isEmpty()) return List.of();

        Set<String> purchased = purchaseRepository.findBookKeysByUserId(userId);
        Map<String, BookProfileTheme> themes = themeRepository.findByBookKeyIn(books.keySet()).stream()
                .collect(Collectors.toMap(BookProfileTheme::getBookKey, Function.identity()));

        return books.entrySet().stream().map(e -> {
            BookCompletion c = e.getValue();
            BookProfileTheme theme = themes.get(e.getKey());
            return new ShopDto.BookThemeItem(c.getId(), e.getKey(), c.getBook().getTitle(), c.getBook().getAuthor(),
                    c.getBook().getCoverImageUrl(), BOOK_THEME_PRICE, purchased.contains(e.getKey()),
                    theme != null && theme.isAiGenerated(), c.getCoverColor());
        }).toList();
    }

    /**
     * 완독한 책의 표지 테마를 포인트로 산다. 포인트 차감 · 구매 기록은 한 트랜잭션으로 먼저 끝내고,
     * 그 뒤에 테마를 찾거나 만든다 — 이미 다른 사람이 사서 테마가 있으면 AI 없이 바로 받고, 처음이면
     * 기본 테마를 바로 주고 AI 표지 테마는 백그라운드에서 만든다 (실패하면 백그라운드 재시도가 채운다).
     *
     * @throws BusinessException SHELF_BOOK_NOT_FOUND(남의 책 · 없는 책), BOOK_THEME_NOT_CERTIFIED(완독 인증 전),
     *                           BOOK_THEME_ALREADY_PURCHASED, NOT_ENOUGH_POINT
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ShopDto.BookThemePurchaseResponse purchaseBookTheme(Long userId, Long bookCompletionId) {
        Paid paid;
        try {
            paid = transactionTemplate.execute(s -> pay(userId, bookCompletionId));
        } catch (DataIntegrityViolationException e) {
            // 같은 책을 거의 동시에 두 번 눌렀을 때 — 먼저 끝난 쪽만 산 것으로 (포인트는 한 번만 빠짐)
            throw new BusinessException(ErrorCode.BOOK_THEME_ALREADY_PURCHASED);
        }
        BookThemeDto theme = bookThemeService.unlockForPurchase(paid.bookId()).orElse(null);
        return new ShopDto.BookThemePurchaseResponse(paid.user(), theme);
    }

    private Paid pay(Long userId, Long bookCompletionId) {
        BookCompletion completion = bookCompletionRepository.findByIdAndUserId(bookCompletionId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHELF_BOOK_NOT_FOUND));
        if (!completion.isCertified()) {
            throw new BusinessException(ErrorCode.BOOK_THEME_NOT_CERTIFIED);
        }
        String bookKey = BookKey.of(completion.getBook());
        if (purchaseRepository.existsByUserIdAndBookKey(userId, bookKey)) {
            throw new BusinessException(ErrorCode.BOOK_THEME_ALREADY_PURCHASED);
        }
        User user = completion.getUser();
        if (user.getRewardPoint() < BOOK_THEME_PRICE) {
            throw new BusinessException(ErrorCode.NOT_ENOUGH_POINT);
        }
        user.spendRewardPoint(BOOK_THEME_PRICE);
        purchaseRepository.saveAndFlush(new BookThemePurchase(user, completion.getBook(), bookKey, BOOK_THEME_PRICE,
                LocalDateTime.now(KST)));
        UserResponseDto dto = UserResponseDto.of(user, bookCompletionRepository.countByUserIdAndCertifiedAtIsNotNull(userId));
        return new Paid(dto, completion.getBook().getId());
    }

    private record Paid(UserResponseDto user, Long bookId) {
    }

    /**
     * 테두리 장식 구매 (상점 아래쪽의 보조 상품)
     *
     * @throws BusinessException SHOP_ITEM_NOT_FOUND, ALREADY_OWNED_ITEM, NOT_ENOUGH_POINT
     */
    @Transactional
    public UserResponseDto purchase(Long userId, String code) {
        ShopItem item = ShopItem.fromCode(code)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHOP_ITEM_NOT_FOUND));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        if (user.owns(item.code())) {
            throw new BusinessException(ErrorCode.ALREADY_OWNED_ITEM);
        }
        if (user.getRewardPoint() < item.price()) {
            throw new BusinessException(ErrorCode.NOT_ENOUGH_POINT);
        }
        user.spendRewardPoint(item.price());
        user.addOwnedItem(item.code());
        return UserResponseDto.of(user, bookCompletionRepository.countByUserIdAndCertifiedAtIsNotNull(userId));
    }
}
