package com.bookcanvas.domain.booktheme;

import com.bookcanvas.domain.book.entity.Book;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 같은 책을 여러 사람이 등록해도 하나로 묶는 책 식별 키.
 *
 * <ul>
 *   <li>ISBN(10 · 13자리)이 있으면 {@code isbn:9788937460449} — 예스24 로 고른 책</li>
 *   <li>없으면 {@code title:데미안|헤르만헤세} — 직접 입력한 책. 대소문자 · 공백 · 기호를 지워서 표기 차이를 흡수한다</li>
 * </ul>
 */
public final class BookKey {

    private static final int MAX_TITLE = 250;
    private static final int MAX_AUTHOR = 150;

    private BookKey() {
    }

    public static String of(Book book) {
        return of(book.getIsbn(), book.getTitle(), book.getAuthor());
    }

    public static String of(String isbn, String title, String author) {
        String digits = isbn == null ? "" : isbn.replaceAll("[^0-9Xx]", "").toUpperCase(Locale.ROOT);
        if (digits.length() == 10 || digits.length() == 13) {
            return "isbn:" + digits;
        }
        return "title:" + cut(normalize(title), MAX_TITLE) + "|" + cut(normalize(author), MAX_AUTHOR);
    }

    /** 전각 · 반각을 맞추고(NFKC) 소문자로, 글자 · 숫자만 남긴다 */
    static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}
