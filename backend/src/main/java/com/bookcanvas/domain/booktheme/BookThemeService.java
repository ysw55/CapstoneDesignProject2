package com.bookcanvas.domain.booktheme;

import com.bookcanvas.domain.book.entity.Book;
import com.bookcanvas.domain.book.entity.BookCompletion;
import com.bookcanvas.domain.book.repository.BookCompletionRepository;
import com.bookcanvas.domain.book.repository.BookRepository;
import com.bookcanvas.domain.booktheme.BookThemeGenerator.BookSnapshot;
import com.bookcanvas.global.ai.GeminiQuotaExceededException;
import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 책 완독 테마 — 책마다 하나를 만들어 두고, 그 책을 완독 인증한 뒤 상점에서 포인트로 산 사람이 쓴다.
 *
 * <ul>
 *   <li><b>사야 열린다</b>: 완독 인증만으로는 테마를 만들지 않는다. 상점에서 사면({@link BookThemePurchase})
 *       그때 {@link #unlockForPurchase} 로 만들고, 목록 · 적용 · 백그라운드 AI 도 산 책만 다룬다.</li>
 *   <li><b>1회 생성 · 공유</b>: 테마는 {@link BookKey} 로 찾는다. 다른 사람이 먼저 사서 이미 있으면 AI 를 부르지 않고 그대로 쓴다.</li>
 *   <li><b>구매는 빠르게</b>: 산 직후에는 기본 테마를 바로 열고, AI 디자인(표지 분석) · 배너 그림은
 *       백그라운드에서 만든다 (수십 초 걸릴 수 있어서). 화면은 {@code generating} 을 보고 잠시 뒤 다시 불러온다.</li>
 *   <li><b>중복 생성 방지</b>: 같은 책 키의 작업은 서버 안에서 한 번만 진행하고(나머지는 그 결과를 기다림),
 *       DB unique 제약(uk_book_theme_key)이 여러 서버 사이의 최종 방어선이다.</li>
 *   <li><b>실패해도 안전</b>: AI 가 실패하면 기본 테마로 남고 백그라운드 재시도({@link #upgradeOne()})가
 *       최대 {@value #MAX_AI_ATTEMPTS}번 다시 해 본다. 실패하면 점점 오래 쉬고, 호출 한도 초과(429)는
 *       시도 횟수로 세지 않고 한동안 멈춘다.</li>
 *   <li>AI 호출은 트랜잭션 밖에서 해서 기다리는 동안 DB 연결을 붙잡지 않는다 (저장만 짧은 트랜잭션).</li>
 * </ul>
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class BookThemeService {

    static final int MAX_AI_ATTEMPTS = 3;
    static final int MAX_IMAGE_ATTEMPTS = 2;
    private static final long WAIT_SECONDS = 180;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    /** 쉬는 시간 상한 · 한도 초과 때 쉬는 시간 */
    private static final long MAX_BACKOFF_MS = 30 * 60 * 1000L;
    private static final long QUOTA_PAUSE_MS = 60 * 60 * 1000L;

    private final BookProfileThemeRepository themeRepository;
    private final BookThemePurchaseRepository purchaseRepository;
    private final BookThemeImageRepository imageRepository;
    private final BookCompletionRepository completionRepository;
    private final BookRepository bookRepository;
    private final BookThemeGenerator generator;
    /** 짧은 저장 · 조회용 새 트랜잭션 */
    private final TransactionTemplate tx;
    /** 책 키 → 진행 중인 작업 (같은 책을 동시에 두 번 만들지 않도록) */
    private final Map<String, CompletableFuture<Long>> inFlight = new ConcurrentHashMap<>();
    /** 인증 직후 AI 작업을 돌리는 곳. null 이면 그 자리에서 바로 (테스트) */
    private final ExecutorService background;

    private long failureBackoffMs; // 테스트에서 바꿀 수 있게 final 아님
    /** true 면 아무도 사지 않은 책의 기본 테마도 미리 AI 테마로 바꿔 둔다 (사면 바로 받도록). 기본은 산 책만 */
    private boolean upgradeUnpurchased;
    private volatile long pausedUntil;
    private volatile int consecutiveFailures;
    private volatile long imagePausedUntil;

    public BookThemeService(BookProfileThemeRepository themeRepository, BookThemePurchaseRepository purchaseRepository,
                            BookThemeImageRepository imageRepository,
                            BookCompletionRepository completionRepository, BookRepository bookRepository,
                            BookThemeGenerator generator, PlatformTransactionManager transactionManager,
                            @Value("${app.book-theme.failure-backoff-ms:60000}") long failureBackoffMs,
                            @Value("${app.book-theme.generate-in-background:true}") boolean generateInBackground,
                            @Value("${app.book-theme.upgrade-unpurchased:false}") boolean upgradeUnpurchased) {
        this.upgradeUnpurchased = upgradeUnpurchased;
        this.themeRepository = themeRepository;
        this.purchaseRepository = purchaseRepository;
        this.imageRepository = imageRepository;
        this.completionRepository = completionRepository;
        this.bookRepository = bookRepository;
        this.generator = generator;
        this.failureBackoffMs = failureBackoffMs;
        this.tx = new TransactionTemplate(transactionManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // Gemini 호출이 몰리지 않도록 하나씩
        this.background = generateInBackground ? Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "book-theme-ai");
            t.setDaemon(true);
            return t;
        }) : null;
    }

    @PreDestroy
    void shutdown() {
        if (background != null) background.shutdownNow();
    }

    /**
     * 상점에서 산 직후: 그 책의 테마를 찾거나(없으면 기본 테마로 바로) 만들어 돌려주고,
     * 아직 AI 테마가 아니면 AI 작업을 시작한다. 다른 사람이 먼저 사서 AI 테마가 있으면 AI 를 부르지 않는다.
     * <b>어떤 경우에도 예외를 던지지 않는다</b> (구매는 이미 끝났으므로 테마 때문에 실패하면 안 된다).
     * 실패하면 empty — 목록을 볼 때 기본 테마가 채워지고 백그라운드 재시도가 AI 테마로 바꾼다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<BookThemeDto> unlockForPurchase(Long bookId) {
        try {
            BookSnapshot book = tx.execute(s -> snapshot(bookRepository.findById(bookId)
                    .orElseThrow(() -> new IllegalArgumentException("책이 없어요. bookId=" + bookId))));
            BookProfileTheme theme = findOrCreateFallback(book);
            if (!needsAi(theme)) return Optional.of(BookThemeDto.from(theme, false));

            Runnable job = () -> {
                try {
                    singleFlight(book.bookKey(), () -> upgrade(theme.getId(), book));
                } catch (Exception e) {
                    log.warn("[BookTheme] AI 테마 작업 실패 - {}: {}", book.title(), e.getMessage());
                }
            };
            if (background == null) {
                job.run();
                BookProfileTheme now = load(theme.getId());
                return Optional.of(BookThemeDto.from(now, false));
            }
            background.submit(job);
            return Optional.of(BookThemeDto.from(theme, true));
        } catch (Exception e) {
            log.warn("[BookTheme] 산 책 테마 준비 실패 - bookId={}: {}", bookId, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 내가 상점에서 산 책 테마 (최근 인증 순). 테마가 아직 없는 책(테마 준비가 실패했던 책 등)은
     * 기본 테마를 바로 만들어 채운다 — AI 는 부르지 않으므로 빠르고, 백그라운드에서 AI 테마로 바뀐다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<BookThemeDto> getMyThemes(Long userId) {
        Set<String> purchased = tx.execute(s -> purchaseRepository.findBookKeysByUserId(userId));
        if (purchased == null || purchased.isEmpty()) return List.of();
        Map<String, BookSnapshot> books = new LinkedHashMap<>();
        tx.execute(s -> completionRepository.findCertifiedWithBookByUserId(userId)).forEach(c -> {
            BookSnapshot b = snapshot(c.getBook());
            if (purchased.contains(b.bookKey())) books.putIfAbsent(b.bookKey(), b);
        });
        if (books.isEmpty()) return List.of();

        Map<String, BookProfileTheme> themes = tx.execute(s -> themeRepository.findByBookKeyIn(books.keySet()).stream()
                .collect(Collectors.toMap(BookProfileTheme::getBookKey, Function.identity())));

        List<BookThemeDto> result = new ArrayList<>();
        for (BookSnapshot book : books.values()) {
            BookProfileTheme theme = themes.get(book.bookKey());
            try {
                if (theme == null) theme = findOrCreateFallback(book);
                result.add(BookThemeDto.from(theme, isGenerating(theme)));
            } catch (Exception e) {
                log.warn("[BookTheme] 테마 준비 실패 - {}: {}", book.bookKey(), e.getMessage());
            }
        }
        return result;
    }

    /**
     * 프로필에 적용할 수 있는 테마인지 확인해 돌려준다 — 그 책 테마를 상점에서 산 사람만 쓸 수 있다.
     * (부르는 쪽 트랜잭션 안에서 실행)
     *
     * @throws BusinessException BOOK_THEME_NOT_FOUND, BOOK_THEME_LOCKED
     */
    public BookProfileTheme getUsableTheme(Long userId, Long themeId) {
        BookProfileTheme theme = themeRepository.findById(themeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOOK_THEME_NOT_FOUND));
        if (!purchaseRepository.existsByUserIdAndBookKey(userId, theme.getBookKey())) {
            throw new BusinessException(ErrorCode.BOOK_THEME_LOCKED);
        }
        return theme;
    }

    /**
     * 백그라운드 재시도 한 번: 기본 테마 하나를 AI 테마로 바꾸거나, 그게 없으면 배너 그림이 없는 AI 테마에 그림을 그린다.
     * 쉬는 중(실패 · 한도 초과)이거나 할 일이 없으면 false.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public boolean upgradeOne() {
        if (!generator.aiAvailable()) return false;
        long now = System.currentTimeMillis();
        if (now < pausedUntil) return false;

        Optional<BookProfileTheme> candidate = first(tx.execute(s -> upgradeUnpurchased
                ? themeRepository.findAnyNeedingAi(MAX_AI_ATTEMPTS, PageRequest.of(0, 1))
                : themeRepository.findPurchasedNeedingAi(MAX_AI_ATTEMPTS, PageRequest.of(0, 1))));
        if (candidate.isPresent()) {
            BookProfileTheme t = candidate.get();
            BookSnapshot book = snapshotOf(t);
            singleFlight(t.getBookKey(), () -> upgrade(t.getId(), book));
            return true;
        }

        if (!generator.imageAvailable() || now < imagePausedUntil) return false;
        Optional<BookProfileTheme> needsImage = first(tx.execute(s ->
                themeRepository.findPurchasedNeedingImage(MAX_IMAGE_ATTEMPTS, PageRequest.of(0, 1))));
        if (needsImage.isEmpty()) return false;
        BookProfileTheme t = needsImage.get();
        singleFlight(t.getBookKey(), () -> {
            drawBanner(t.getId(), snapshotOf(t), t.getMood());
            return t.getId();
        });
        return true;
    }

    /**
     * 상점에서 산 책 중 테마가 없는 책에 기본 테마를 채운다 (서버 시작 시 — 사자마자 테마 준비가 실패했던 책 등).
     * 아무도 사지 않은 책은 건드리지 않는다.
     *
     * @return 새로 만든 테마 수
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int backfillFallbackThemes() {
        Map<String, BookSnapshot> books = new LinkedHashMap<>();
        tx.execute(s -> purchaseRepository.findPurchasedBooks()).forEach(b -> {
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
                findOrCreateFallback(book);
                created++;
            } catch (Exception e) {
                log.warn("[BookTheme] 기본 테마 채우기 실패 - {}: {}", book.bookKey(), e.getMessage());
            }
        }
        return created;
    }

    /**
     * 상점 개편 전 데이터 옮기기 (한 번만): 이미 쓰고 있던 테마와, AI 테마가 만들어져 있던 완독 책을
     * 0P 구매 기록으로 남겨 그대로 쓸 수 있게 한다. 구매 기록이 하나라도 있으면 이미 옮긴 것으로 보고 건너뛴다.
     *
     * @return 새로 남긴 구매 기록 수
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int grantLegacyPurchases() {
        Integer granted = tx.execute(s -> {
            if (purchaseRepository.count() > 0) return 0;
            List<BookCompletion> certified = completionRepository.findAllCertifiedWithBookAndUser();
            if (certified.isEmpty()) return 0;
            Set<String> keys = certified.stream().map(c -> BookKey.of(c.getBook())).collect(Collectors.toSet());
            Map<String, BookProfileTheme> themes = themeRepository.findByBookKeyIn(keys).stream()
                    .collect(Collectors.toMap(BookProfileTheme::getBookKey, Function.identity()));

            LocalDateTime now = LocalDateTime.now(KST);
            Set<String> done = new HashSet<>();
            int count = 0;
            for (BookCompletion c : certified) {
                String key = BookKey.of(c.getBook());
                BookProfileTheme theme = themes.get(key);
                BookProfileTheme worn = c.getUser().getProfileBookTheme();
                boolean wearing = worn != null && key.equals(worn.getBookKey());
                boolean aiReady = theme != null && theme.isAiGenerated();
                if (!wearing && !aiReady) continue;
                if (!done.add(c.getUser().getId() + "|" + key)) continue;
                purchaseRepository.save(new BookThemePurchase(c.getUser(), c.getBook(), key, 0, now));
                count++;
            }
            return count;
        });
        return granted == null ? 0 : granted;
    }

    // =========================================================================

    private static <T> Optional<T> first(List<T> list) {
        return list == null || list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /** AI 디자인이 아직 필요한지 (기본 테마이고 시도 횟수가 남음) */
    private boolean needsAi(BookProfileTheme t) {
        return !t.isAiGenerated() && t.getAiAttempts() < MAX_AI_ATTEMPTS && generator.aiAvailable();
    }

    /** 화면에 '만드는 중'으로 보일지: AI 디자인을 기다리거나, 그림 모델이 있는데 그림을 기다리는 중 */
    private boolean isGenerating(BookProfileTheme t) {
        if (needsAi(t)) return true;
        return t.isAiGenerated() && t.getBannerImageAt() == null && t.getImageAttempts() < MAX_IMAGE_ATTEMPTS
                && generator.imageAvailable() && System.currentTimeMillis() >= imagePausedUntil;
    }

    /** 이 책의 테마를 찾거나 기본 테마로 바로 만든다 (같은 책을 동시에 만들면 한 번만) */
    private BookProfileTheme findOrCreateFallback(BookSnapshot book) {
        Optional<BookProfileTheme> existing = tx.execute(s -> themeRepository.findByBookKey(book.bookKey()));
        if (existing.isPresent()) {
            BookProfileTheme t = existing.get();
            // 예스24 연결로 표지가 새로 생겼으면 반영 (다음 AI 작업이 표지를 보도록)
            if (book.coverImageUrl() != null && !book.coverImageUrl().equals(t.getCoverImageUrl())) {
                tx.executeWithoutResult(s -> themeRepository.findById(t.getId()).ifPresent(x -> x.updateCover(book.coverImageUrl())));
                return load(t.getId());
            }
            return t;
        }
        Long id = singleFlight(book.bookKey(), () -> {
            Optional<BookProfileTheme> again = tx.execute(s -> themeRepository.findByBookKey(book.bookKey()));
            if (again.isPresent()) return again.get().getId();
            BookThemeSpec.Parsed design = generator.fallback(book);
            try {
                return tx.execute(s -> themeRepository.saveAndFlush(BookProfileTheme.create(
                        book.bookKey(), book.title(), book.author(), book.coverImageUrl(),
                        design.themeName(), design.mood(), design.spec(), false, 0, null)).getId());
            } catch (DataIntegrityViolationException e) {
                // 다른 서버가 같은 책 테마를 먼저 저장한 경우 — 그것을 쓴다
                return tx.execute(s -> themeRepository.findByBookKey(book.bookKey()).orElseThrow()).getId();
            }
        });
        return load(id);
    }

    /**
     * 기본 테마를 AI 테마로 바꿔 보고, 되면 배너 그림도 그려 본다.
     * 실패하면 시도 횟수를 늘리고 쉬는 시간을 늘린다. 한도 초과는 횟수로 세지 않고 오래 쉰다.
     */
    private Long upgrade(Long themeId, BookSnapshot book) {
        BookProfileTheme current = load(themeId);
        if (current.isAiGenerated()) return themeId; // 기다리는 동안 다른 작업이 이미 바꿈

        BookThemeSpec.Parsed design;
        try {
            design = generator.generateWithAi(book);
        } catch (GeminiQuotaExceededException e) {
            pause(QUOTA_PAUSE_MS);
            log.warn("[BookTheme] {} 호출 한도를 다 썼어요 - {} 는 기본 테마로 두고 {}분 쉬어요",
                    e.getModel(), book.title(), QUOTA_PAUSE_MS / 60_000);
            return themeId;
        } catch (Exception e) {
            log.warn("[BookTheme] AI 테마 생성 실패 - {}: {}", book.title(), e.getMessage());
            tx.executeWithoutResult(s -> themeRepository.findById(themeId).ifPresent(t -> t.recordFailedAttempt(LocalDateTime.now(KST))));
            backOff();
            return themeId;
        }

        LocalDateTime now = LocalDateTime.now(KST);
        tx.executeWithoutResult(s -> {
            BookProfileTheme theme = themeRepository.findById(themeId).orElseThrow();
            if (theme.isAiGenerated()) return;
            theme.upgradeToAi(design.themeName(), design.mood(), design.spec(), now);
        });
        log.info("[BookTheme] AI 테마로 바꿈 - {} → {}", book.title(), design.themeName());
        consecutiveFailures = 0;
        drawBanner(themeId, book, design.mood());
        return themeId;
    }

    /** 표지 그림체로 이어 그린 배너 그림을 만들어 저장 (그림 모델이 없거나 쉬는 중이면 건너뜀) */
    private void drawBanner(Long themeId, BookSnapshot book, String mood) {
        if (!generator.imageAvailable() || System.currentTimeMillis() < imagePausedUntil) return;
        try {
            Optional<byte[]> art = generator.generateBannerArt(book, mood);
            if (art.isEmpty()) return;
            LocalDateTime now = LocalDateTime.now(KST);
            tx.executeWithoutResult(s -> {
                imageRepository.findById(themeId).ifPresentOrElse(
                        img -> img.replace("image/jpeg", art.get()),
                        () -> imageRepository.save(new BookThemeImage(themeId, "image/jpeg", art.get())));
                themeRepository.findById(themeId).ifPresent(t -> t.bannerImageSaved(now));
            });
            log.info("[BookTheme] 배너 그림 완성 - {} ({}KB)", book.title(), art.get().length / 1024);
        } catch (GeminiQuotaExceededException e) {
            imagePausedUntil = System.currentTimeMillis() + QUOTA_PAUSE_MS;
            log.warn("[BookTheme] 그림 모델 {} 호출 한도를 다 썼어요 - {}분 동안 그림 없이 표지로 보여 줘요",
                    e.getModel(), QUOTA_PAUSE_MS / 60_000);
        } catch (Exception e) {
            log.warn("[BookTheme] 배너 그림 실패 - {}: {}", book.title(), e.getMessage());
            tx.executeWithoutResult(s -> themeRepository.findById(themeId).ifPresent(BookProfileTheme::recordFailedImageAttempt));
        }
    }

    /** 실패할수록 두 배씩 쉰다 (기본 간격부터 최대 30분) */
    private void backOff() {
        int failures = ++consecutiveFailures;
        long backoff = Math.min(MAX_BACKOFF_MS, failureBackoffMs << Math.min(failures - 1, 10));
        pause(backoff);
        if (backoff > 0) log.info("[BookTheme] AI 가 실패해서 {}초 쉬었다가 다시 시도해요", backoff / 1000);
    }

    private void pause(long ms) {
        pausedUntil = Math.max(pausedUntil, System.currentTimeMillis() + ms);
    }

    private BookSnapshot snapshotOf(BookProfileTheme t) {
        return new BookSnapshot(null, t.getBookKey(), t.getBookTitle(), t.getAuthor(), t.getCoverImageUrl(), List.of());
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
