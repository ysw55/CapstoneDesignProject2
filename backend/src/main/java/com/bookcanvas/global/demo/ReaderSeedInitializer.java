package com.bookcanvas.global.demo;

import com.bookcanvas.domain.book.dto.BookCompletionRequestDto;
import com.bookcanvas.domain.book.dto.ShelfBookRequestDto;
import com.bookcanvas.domain.book.service.BookCompletionService;
import com.bookcanvas.domain.book.service.BookShelfService;
import com.bookcanvas.domain.quote.dto.CommentDto;
import com.bookcanvas.domain.quote.dto.QuoteRequestDto;
import com.bookcanvas.domain.quote.service.QuoteService;
import com.bookcanvas.domain.shop.ShopService;
import com.bookcanvas.domain.user.dto.ProfileSkinRequestDto;
import com.bookcanvas.domain.user.dto.SignupRequestDto;
import com.bookcanvas.domain.user.entity.User;
import com.bookcanvas.domain.user.repository.UserRepository;
import com.bookcanvas.domain.user.service.AuthService;
import com.bookcanvas.global.config.DemoProperties;
import com.bookcanvas.global.demo.ReaderSeedData.Post;
import com.bookcanvas.global.demo.ReaderSeedData.Reader;
import com.bookcanvas.global.demo.ReaderSeedData.Shelf;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 실제 회원처럼 보이는 시연 계정 10명 (app.demo.seed-enabled=true 일 때, 데이터는 {@link ReaderSeedData}).
 *
 * <p><b>실제 API 와 같은 경로로 넣는다</b> — 엔티티를 직접 만들지 않고 회원가입 · 책장 추가 · 완독 인증 ·
 * 상점 구매 · 프로필 꾸미기 · 글쓰기 · 좋아요 · 댓글 서비스를 그대로 호출한다.
 * 그래서 비밀번호 BCrypt 저장, 독후감 200자 검증, 인증 보상(+100P · 기본 스킨), 상점 포인트 차감 등이
 * 화면에서 직접 한 것과 똑같이 맞는다.
 *
 * <p><b>멱등</b> — 계정마다 이메일이 이미 있으면 그 계정은 통째로 건너뛴다 (탈퇴 후 다시 켜면 그 계정만 새로 생긴다).
 * 계정마다 따로 트랜잭션을 걸어, 한 계정이 실패해도 나머지와 서버 시작에는 영향이 없다.
 */
@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class ReaderSeedInitializer implements ApplicationRunner {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    /** 책장 표지 색 (프론트 COVER_PALETTE 와 같은 딥그린 + 무채색) — 책 순서대로 돌려 쓴다 */
    private static final String[] COVER_COLORS = {"#1B4D3E", "#212529", "#E9ECEF", "#2F6B57", "#495057", "#ADB5BD"};

    private final DemoProperties demoProperties;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final BookShelfService bookShelfService;
    private final BookCompletionService bookCompletionService;
    private final ShopService shopService;
    private final QuoteService quoteService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public void run(ApplicationArguments args) {
        if (!demoProperties.seedEnabled()) return;

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        LocalDate today = LocalDate.now(KST);
        // 이번 실행에서 새로 쓴 글: 작성자 이메일 → 글 id 목록 (좋아요 · 댓글은 새 글에만 단다)
        Map<String, List<Long>> newPosts = new LinkedHashMap<>();

        for (Reader reader : ReaderSeedData.READERS) {
            if (userRepository.existsByEmail(reader.email())) continue;
            try {
                List<Long> postIds = tx.execute(status -> seedReader(reader, today));
                newPosts.put(reader.email(), postIds);
            } catch (RuntimeException e) {
                log.warn("[Seed] 시연 회원 {} 생성 실패 — 건너뜁니다: {}", reader.email(), e.getMessage());
            }
        }
        if (newPosts.isEmpty()) return;

        try {
            tx.executeWithoutResult(status -> reactToNewPosts(newPosts));
        } catch (RuntimeException e) {
            log.warn("[Seed] 시연 회원 좋아요 · 댓글 생성 실패: {}", e.getMessage());
        }
        log.info("[Seed] 시연 회원 {}명을 만들었어요 (비밀번호 {})", newPosts.size(), ReaderSeedData.PASSWORD);
    }

    /** 한 명: 가입 → 책장 → 완독 인증 → (상점 · 프로필) → 글쓰기. 새 글 id 를 돌려준다 */
    private List<Long> seedReader(Reader reader, LocalDate today) {
        authService.signup(new SignupRequestDto(reader.email(), ReaderSeedData.PASSWORD, reader.nickname()));
        Long userId = userRepository.findByEmail(reader.email()).orElseThrow().getId();

        // 책장에 꽂고, 인증할 책은 같은 날짜로 완독 인증 (책장에 있던 책을 인증하는 실제 흐름과 같음)
        List<Shelf> shelf = reader.shelf();
        for (int i = 0; i < shelf.size(); i++) {
            Shelf s = shelf.get(i);
            LocalDate completedAt = completedAt(today, s.monthsAgo(), s.day());
            String color = COVER_COLORS[i % COVER_COLORS.length];
            bookShelfService.addBook(userId, new ShelfBookRequestDto(
                    s.title(), s.author(), completedAt, color, null, null, null, null, null, null));
            if (s.certified()) {
                bookCompletionService.certifyCompletion(userId, new BookCompletionRequestDto(
                        s.title(), s.author(), null, null, null, completedAt, s.review(), color));
            }
        }

        // 모은 포인트로 테두리를 사고, 프로필 배경색과 함께 적용 (꾸미지 않는 사람은 인증 기본 스킨 그대로)
        if (reader.frame() != null) {
            shopService.purchase(userId, reader.frame());
        }
        if (reader.background() != null || reader.frame() != null) {
            authService.updateProfileSkin(userId, new ProfileSkinRequestDto(reader.background(), null, reader.frame(), null));
        }

        List<Long> postIds = new ArrayList<>();
        for (Post p : reader.posts()) {
            postIds.add(quoteService.create(userId, new QuoteRequestDto(p.title(), p.author(), p.content(), p.tag())).quoteId());
        }
        return postIds;
    }

    /** 새 글마다 정해진 수만큼 다른 시드 회원이 좋아요, 정해진 댓글 달기 */
    private void reactToNewPosts(Map<String, List<Long>> newPosts) {
        List<Long> readerIds = ReaderSeedData.READERS.stream()
                .map(r -> userRepository.findByEmail(r.email()))
                .flatMap(Optional::stream)
                .map(User::getId)
                .toList();

        int n = 0;
        for (Map.Entry<String, List<Long>> entry : newPosts.entrySet()) {
            Long authorId = userRepository.findByEmail(entry.getKey()).orElseThrow().getId();
            for (Long quoteId : entry.getValue()) {
                int likes = ReaderSeedData.LIKE_COUNTS[n % ReaderSeedData.LIKE_COUNTS.length];
                // 누를 사람을 글마다 다르게: 회원 목록을 글 순번만큼 돌려서 앞에서부터
                for (int k = 0, given = 0; k < readerIds.size() && given < likes; k++) {
                    Long likerId = readerIds.get((n + k) % readerIds.size());
                    if (likerId.equals(authorId)) continue;
                    quoteService.like(likerId, quoteId);
                    given++;
                }
                n++;
            }
        }

        for (String[] c : ReaderSeedData.COMMENTS) {
            List<Long> posts = newPosts.get(c[1]);
            int index = Integer.parseInt(c[2]);
            Optional<User> commenter = userRepository.findByEmail(c[0]);
            if (posts == null || index >= posts.size() || commenter.isEmpty()) continue;
            quoteService.addComment(commenter.get().getId(), posts.get(index), new CommentDto.Request(c[3]));
        }
    }

    /** 'n달 전 d일' → 날짜. 그 달에 없는 날은 말일로, 이번 달의 앞으로 올 날은 오늘로 맞춘다 */
    public static LocalDate completedAt(LocalDate today, int monthsAgo, int day) {
        YearMonth month = YearMonth.from(today).minusMonths(monthsAgo);
        LocalDate date = month.atDay(Math.min(day, month.lengthOfMonth()));
        return date.isAfter(today) ? today : date;
    }
}
