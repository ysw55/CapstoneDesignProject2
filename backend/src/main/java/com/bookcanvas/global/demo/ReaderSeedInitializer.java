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
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * 실제 회원처럼 보이는 시연 계정 10명 (app.demo.seed-enabled=true 일 때, 데이터는 {@link ReaderSeedData}).
 *
 * <p><b>실제 API 와 같은 경로로 넣는다</b> — 엔티티를 직접 만들지 않고 회원가입 · 책장 추가 · 완독 인증 ·
 * 상점 구매 · 프로필 꾸미기 · 글쓰기 · 좋아요 · 댓글 서비스를 그대로 호출한다.
 * 그래서 비밀번호 BCrypt 저장, 독후감 200자 검증, 인증 보상(+50P · 기본 스킨), 받은 좋아요 포인트(1개당 1P), 상점 포인트 차감 등이
 * 화면에서 직접 한 것과 똑같이 맞는다.
 *
 * <p><b>멱등</b> — 계정마다 이메일이 이미 있으면 그 계정은 통째로 건너뛴다 (탈퇴 후 다시 켜면 그 계정만 새로 생긴다).
 * 계정마다 따로 트랜잭션을 걸어, 한 계정이 실패해도 나머지와 서버 시작에는 영향이 없다.
 *
 * <p><b>글 시간 섞기</b> — 글은 계정 순서대로 한꺼번에 써져서 피드가 "한 사람 글 2개씩" 줄을 선다.
 * 그래서 시드 회원 글의 작성 시간을 원래 쓴 시각 이전 2주 안에서 무작위로 흩어 실제 사람들이 올린 것처럼 섞는다.
 * 이미 흩어진 글(가장 이른 글과 늦은 글이 1시간 넘게 차이)은 다시 건드리지 않는다.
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
    private final EntityManager entityManager;

    /** 시드 글을 흩어 놓는 기간: 원래 쓴 시각부터 이만큼 전까지 */
    private static final Duration SPREAD = Duration.ofDays(14);
    private static final Duration MIN_AGO = Duration.ofMinutes(20);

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
        if (!newPosts.isEmpty()) {
            try {
                tx.executeWithoutResult(status -> reactToNewPosts(newPosts));
            } catch (RuntimeException e) {
                log.warn("[Seed] 시연 회원 좋아요 · 댓글 생성 실패: {}", e.getMessage());
            }
            log.info("[Seed] 시연 회원 {}명을 만들었어요 (비밀번호 {})", newPosts.size(), ReaderSeedData.PASSWORD);
        }

        try {
            Integer spread = tx.execute(status -> spreadPostTimes());
            if (spread != null && spread > 0) log.info("[Seed] 시연 회원 글 {}개의 작성 시간을 최근 2주 안에서 섞었어요", spread);
        } catch (RuntimeException e) {
            log.warn("[Seed] 시연 회원 글 시간 섞기 실패: {}", e.getMessage());
        }
    }

    /**
     * 시드 회원 글이 한꺼번에 써진 상태(1시간 안에 몰려 있음)면 작성 시간을 최근 2주 안에서 무작위로 흩는다.
     * 피드는 최신순이라 계정이 뒤섞여 보인다. 이미 흩어져 있으면 아무것도 하지 않는다.
     *
     * @return 시간을 바꾼 글 수
     */
    private int spreadPostTimes() {
        List<String> emails = ReaderSeedData.READERS.stream().map(Reader::email).toList();
        List<Object[]> rows = entityManager.createQuery(
                        "select q.id, q.createdAt from Quote q where q.user.email in :emails", Object[].class)
                .setParameter("emails", emails)
                .getResultList();
        if (rows.size() < 2) return 0;

        LocalDateTime earliest = rows.stream().map(r -> (LocalDateTime) r[1]).min(LocalDateTime::compareTo).orElseThrow();
        LocalDateTime latest = rows.stream().map(r -> (LocalDateTime) r[1]).max(LocalDateTime::compareTo).orElseThrow();
        if (Duration.between(earliest, latest).compareTo(Duration.ofHours(1)) > 0) return 0;

        List<Long> ids = new ArrayList<>(rows.stream().map(r -> (Long) r[0]).toList());
        Random random = new Random();
        Collections.shuffle(ids, random);
        // 원래 쓴 시각보다 앞으로만 옮긴다 — 그 뒤에 달린 댓글 · 좋아요가 글보다 먼저인 것처럼 보이지 않도록
        LocalDateTime base = earliest.minus(MIN_AGO);
        long spanMinutes = SPREAD.toMinutes();
        for (Long id : ids) {
            LocalDateTime at = base.minusMinutes((long) (random.nextDouble() * spanMinutes));
            entityManager.createQuery("update Quote q set q.createdAt = :at where q.id = :id")
                    .setParameter("at", at)
                    .setParameter("id", id)
                    .executeUpdate();
        }
        return ids.size();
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
