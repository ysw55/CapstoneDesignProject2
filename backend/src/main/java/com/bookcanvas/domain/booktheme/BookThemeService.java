package com.bookcanvas.domain.booktheme;

import com.bookcanvas.domain.book.entity.Book;
import com.bookcanvas.domain.book.repository.BookCompletionRepository;
import com.bookcanvas.domain.book.repository.BookRepository;
import com.bookcanvas.domain.booktheme.BookThemeGenerator.BookSnapshot;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 책 완독 테마 — 책마다 하나를 만들어 두고, 그 책을 완독 인증한 사람에게 해금한다.
 *
 * <ul>
 *   <li><b>1회 생성 · 공유</b>: 테마는 {@link BookKey} 로 찾는다. 있으면 AI 를 부르지 않고 그대로 쓴다.</li>
 *   <li><b>중복 생성 방지</b>: 같은 책 키의 생성은 서버 안에서 한 번만 진행하고(나머지 요청은 그 결과를 기다림),
 *       DB unique 제약(uk_book_theme_key)이 여러 서버 사이의 최종 방어선이다.</li>
 *   <li><b>실패해도 안전</b>: AI 가 실패하거나 키가 없으면 기본 테마를 저장하고, 같은 책 재인증 ·
 *       백그라운드 재시도({@link #upgradeOne()}) 때 AI 테마로 바꾼다 (최대 {@value #MAX_AI_ATTEMPTS}번).</li>
 *   <li>AI 호출은 트랜잭션 밖에서 해서 기다리는 동안 DB 연결을 붙잡지 않는다 (저장만 짧은 트랜잭션).</li>
 * </ul>
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class BookThemeService {

    static final int MAX_AI_ATTEMPTS = 3;
    private static final long WAIT_SECONDS = 40;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final BookProfileThemeRepository themeRepository;
    private final BookCompletionRepository completionRepository;
    private final BookRepository bookRepository;
    private final BookThemeGenerator generator;
    /** 짧은 저장 · 조회용 새 트랜잭션 */
    private final TransactionTemplate tx;
    /** 책 키 → 진행 중인 생성 작업 (같은 책을 동시에 두 번 만들지 않도록) */
    private final Map<String, CompletableFuture<Long>> inFlight = new ConcurrentHashMap<>();
    /**
     * 백그라운드 재시도 쉬는 시간: AI 가 실패하면 기본 간격(1분)부터 두 배씩 최대 30분까지 쉰다.
     * Gemini 가 잠깐 과부하(503)일 때 테마마다 시도 횟수 3번을 몇 분 만에 다 써 버리지 않도록.
     */
    private static final long MAX_BACKOFF_MS = 30 * 60 * 1000L;
    private long failureBackoffMs; // 테스트에서 바꿀 수 있게 final 아님
    private volatile long pausedUntil;
    private volatile int consecutiveFailures;

    public BookThemeService(BookProfileThemeRepository themeRepository, BookCompletionRepository completionRepository,
                            BookRepository bookRepository, BookThemeGenerator generator,
                            PlatformTransactionManager transactionManager,
                            @Value("${app.book-theme.failure-backoff-ms:60000}") long failureBackoffMs) {
        this.failureBackoffMs = failureBackoffMs;
        this.themeRepository = themeRepository;
        this.completionRepository = completionRepository;
        this.bookRepository = bookRepository;
        this.generator = generator;
        this.tx = new TransactionTemplate(transactionManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * 완독 인증 직후: 그 책의 테마를 찾거나 만들어 돌려준다. <b>어떤 경우에도 예외를 던지지 않는다</b>
     * (인증은 이미 끝났으므로 테마 때문에 실패하면 안 된다). 실패하면 empty.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<BookThemeDto> unlockAfterCompletion(Long bookId) {
        try {
            return Optional.of(BookThemeDto.from(ensureTheme(bookId, true)));
        } catch (Exception e) {
            log.warn("[BookTheme] 완독 테마 해금 실패 - bookId={}: {}", bookId, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 내가 완독 인증한 책들의 테마 (최근 인증 순). 테마가 아직 없는 책(기능 이전에 인증한 책 등)은
     * 기본 테마를 바로 만들어 채운다 — AI 는 부르지 않으므로 빠르고, 백그라운드에서 AI 테마로 바뀐다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<BookThemeDto> getMyThemes(Long userId) {
        Map<String, BookSnapshot> books = new LinkedHashMap<>();
        tx.execute(s -> completionRepository.findCertifiedWithBookByUserId(userId)).forEach(c -> {
            BookSnapshot b = snapshot(c.getBook());
            books.putIfAbsent(b.bookKey(), b);
        });
        if (books.isEmpty()) return List.of();

        Map<String, BookProfileTheme> themes = tx.execute(s -> themeRepository.findByBookKeyIn(books.keySet()).stream()
                .collect(Collectors.toMap(BookProfileTheme::getBookKey, Function.identity())));

        List<BookThemeDto> result = new ArrayList<>();
        for (BookSnapshot book : books.values()) {
            BookProfileTheme theme = themes.get(book.bookKey());
            try {
                if (theme == null) theme = createOrGet(book, false);
                result.add(BookThemeDto.from(theme));
            } catch (Exception e) {
                log.warn("[BookTheme] 테마 준비 실패 - {}: {}", book.bookKey(), e.getMessage());
            }
        }
        return result;
    }

    /**
     * 프로필에 적용할 수 있는 테마인지 확인해 돌려준다 — 그 책을 실제로 완독 인증한 사람만 쓸 수 있다.
     * (부르는 쪽 트랜잭션 안에서 실행)
     *
     * @throws BusinessException BOOK_THEME_NOT_FOUND, BOOK_THEME_LOCKED
     */
    public BookProfileTheme getUsableTheme(Long userId, Long themeId) {
        BookProfileTheme theme = themeRepository.findById(themeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOOK_THEME_NOT_FOUND));
        boolean certified = completionRepository.findCertifiedWithBookByUserId(userId).stream()
                .anyMatch(c -> BookKey.of(c.getBook()).equals(theme.getBookKey()));
        if (!certified) {
            throw new BusinessException(ErrorCode.BOOK_THEME_LOCKED);
        }
        return theme;
    }

    /**
     * 백그라운드 재시도: 아직 기본 테마인 것 하나를 AI 테마로 바꿔 본다.
     *
     * @return 시도했으면 true (AI 를 쓸 수 없거나 바꿀 테마가 없으면 false)
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public boolean upgradeOne() {
        if (!generator.aiAvailable()) return false;
        if (System.currentTimeMillis() < pausedUntil) return false;
        Optional<BookProfileTheme> candidate = tx.execute(s ->
                themeRepository.findFirstByAiGeneratedFalseAndAiAttemptsLessThanOrderByAiAttemptsAscIdAsc(MAX_AI_ATTEMPTS));
        if (candidate == null || candidate.isEmpty()) return false;

        BookProfileTheme t = candidate.get();
        BookSnapshot book = new BookSnapshot(null, t.getBookKey(), t.getBookTitle(), t.getAuthor(), t.getCoverImageUrl(), List.of());
        singleFlight(t.getBookKey(), () -> upgrade(t.getId(), book));
        boolean upgraded = Boolean.TRUE.equals(tx.execute(s ->
                themeRepository.findById(t.getId()).map(BookProfileTheme::isAiGenerated).orElse(true)));
        if (upgraded) {
            consecutiveFailures = 0;
            pausedUntil = 0;
        } else {
            int failures = ++consecutiveFailures;
            long backoff = Math.min(MAX_BACKOFF_MS, failureBackoffMs << Math.min(failures - 1, 10));
            pausedUntil = System.currentTimeMillis() + backoff;
            if (backoff > 0) log.info("[BookTheme] AI 가 실패해서 {}초 쉬었다가 다시 시도해요", backoff / 1000);
        }
        return true;
    }

    /**
     * 완독 인증된 책 중 테마가 없는 책에 기본 테마를 채운다 (서버 시작 시 — 기능 이전 데이터 · 시연 데이터용).
     *
     * @return 새로 만든 테마 수
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int backfillFallbackThemes() {
        Map<String, BookSnapshot> books = new LinkedHashMap<>();
        tx.execute(s -> completionRepository.findCertifiedBooks()).forEach(b -> {
            BookSnapshot snap = snapshot(b);
            books.putIfAbsent(snap.bookKey(), snap);
        });
        if (books.isEmpty()) return 0;

        Set<String> existing = new HashSet<>(tx.execute(s -> themeRepository.findByBookKeyIn(books.keySet()).stream()
                .map(BookProfileTheme::getBookKey).toList()));
        int created = 0;
        for (BookSnapshot book : books.values()) {
            if (existing.contains(book.bookKey())) continue;
            try {
                createOrGet(book, false);
                created++;
            } catch (Exception e) {
                log.warn("[BookTheme] 기본 테마 채우기 실패 - {}: {}", book.bookKey(), e.getMessage());
            }
        }
        return created;
    }

    // =========================================================================

    /** 책의 테마를 찾거나 만든다. 이미 있는데 기본 테마면(allowAi 일 때) 이번에 AI 테마로 바꿔 본다 */
    private BookProfileTheme ensureTheme(Long bookId, boolean allowAi) {
        BookSnapshot book = tx.execute(s -> snapshot(bookRepository.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("책이 없어요. bookId=" + bookId))));
        Optional<BookProfileTheme> existing = tx.execute(s -> themeRepository.findByBookKey(book.bookKey()));
        if (existing.isPresent()) {
            BookProfileTheme t = existing.get();
            if (allowAi && !t.isAiGenerated() && t.getAiAttempts() < MAX_AI_ATTEMPTS && generator.aiAvailable()) {
                singleFlight(book.bookKey(), () -> upgrade(t.getId(), book));
                return load(t.getId());
            }
            return t;
        }
        return createOrGet(book, allowAi);
    }

    /** 이 책의 첫 테마를 만든다 (같은 책을 동시에 만들면 한 번만 만들고 나머지는 그 결과를 쓴다) */
    private BookProfileTheme createOrGet(BookSnapshot book, boolean allowAi) {
        Long id = singleFlight(book.bookKey(), () -> {
            Optional<BookProfileTheme> again = tx.execute(s -> themeRepository.findByBookKey(book.bookKey()));
            if (again.isPresent()) return again.get().getId();

            boolean triedAi = allowAi && generator.aiAvailable();
            BookThemeSpec.Parsed design = triedAi ? tryAi(book) : null;
            boolean ai = design != null;
            BookThemeSpec.Parsed finalDesign = ai ? design : generator.fallback(book);
            LocalDateTime attemptedAt = triedAi ? LocalDateTime.now(KST) : null;
            try {
                return tx.execute(s -> themeRepository.saveAndFlush(BookProfileTheme.create(
                        book.bookKey(), book.title(), book.author(), book.coverImageUrl(),
                        finalDesign.themeName(), finalDesign.mood(), finalDesign.spec(),
                        ai, triedAi ? 1 : 0, attemptedAt)).getId());
            } catch (DataIntegrityViolationException e) {
                // 다른 서버가 같은 책 테마를 먼저 저장한 경우 — 그것을 쓴다
                return tx.execute(s -> themeRepository.findByBookKey(book.bookKey()).orElseThrow()).getId();
            }
        });
        return load(id);
    }

    /** 기본 테마를 AI 테마로 바꿔 본다. 실패하면 시도 횟수만 늘린다 */
    private Long upgrade(Long themeId, BookSnapshot book) {
        BookThemeSpec.Parsed design = tryAi(book);
        LocalDateTime now = LocalDateTime.now(KST);
        tx.executeWithoutResult(s -> {
            BookProfileTheme theme = themeRepository.findById(themeId).orElseThrow();
            if (theme.isAiGenerated()) return; // 그사이 다른 곳에서 바꿈
            if (design != null) {
                theme.upgradeToAi(design.themeName(), design.mood(), design.spec(), now);
                log.info("[BookTheme] AI 테마로 바꿈 - {} → {}", book.title(), design.themeName());
            } else {
                theme.recordFailedAttempt(now);
            }
        });
        return themeId;
    }

    private BookThemeSpec.Parsed tryAi(BookSnapshot book) {
        try {
            return generator.generateWithAi(book);
        } catch (Exception e) {
            log.warn("[BookTheme] AI 테마 생성 실패 - {}: {}", book.title(), e.getMessage());
            return null;
        }
    }

    /**
     * 같은 책 키의 작업을 서버 안에서 한 번만 실행한다. 이미 누가 하고 있으면 그 결과를 기다린다.
     */
    private Long singleFlight(String key, Supplier<Long> work) {
        CompletableFuture<Long> mine = new CompletableFuture<>();
        CompletableFuture<Long> running = inFlight.putIfAbsent(key, mine);
        if (running != null) {
            try {
                return running.get(WAIT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("테마 생성을 기다리다 중단됐어요.", e);
            } catch (ExecutionException | TimeoutException e) {
                throw new IllegalStateException("함께 기다리던 테마 생성이 실패했어요.", e);
            }
        }
        try {
            Long id = work.get();
            mine.complete(id);
            return id;
        } catch (RuntimeException e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(key, mine);
        }
    }

    private BookProfileTheme load(Long id) {
        return tx.execute(s -> themeRepository.findById(id).orElseThrow());
    }

    private static BookSnapshot snapshot(Book b) {
        return new BookSnapshot(b.getId(), BookKey.of(b), b.getTitle(), b.getAuthor(), b.getCoverImageUrl(),
                b.getCoverPaletteColors());
    }
}
