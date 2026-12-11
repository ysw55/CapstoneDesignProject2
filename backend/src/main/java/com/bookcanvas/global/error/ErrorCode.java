package com.bookcanvas.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * API 에러 코드 목록.
 * 프론트엔드는 {@code code} 값으로 분기하고, {@code message} 는 사용자에게 그대로 보여줄 수 있습니다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // ── 공통 ──
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 다시 확인해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했어요. 잠시 후 다시 시도해 주세요."),

    // ── 인증 ──
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "인증 정보가 올바르지 않아요. 다시 로그인해 주세요."),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "로그인이 만료됐어요. 다시 로그인해 주세요."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않아요."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근 권한이 없어요."),
    DEMO_LOGIN_DISABLED(HttpStatus.FORBIDDEN, "시연용 간편 로그인이 꺼져 있어요."),
    UNSUPPORTED_PROVIDER(HttpStatus.BAD_REQUEST, "지원하지 않는 로그인 방식이에요."),

    // ── 회원 ──
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일이에요."),
    DUPLICATE_USERNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임이에요."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 사용자예요."),
    PROFILE_NOT_FOUND(HttpStatus.NOT_FOUND, "프로필을 볼 수 없어요. 탈퇴했거나 차단한 사용자예요."),
    INVALID_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않아요."),
    SAME_AS_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "새 비밀번호가 현재 비밀번호와 같아요."),
    SOCIAL_ACCOUNT_PASSWORD(HttpStatus.BAD_REQUEST, "소셜 로그인 계정은 비밀번호를 변경할 수 없어요."),

    // ── 상점 ──
    SHOP_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 상품이에요."),
    ALREADY_OWNED_ITEM(HttpStatus.CONFLICT, "이미 가지고 있는 상품이에요."),
    NOT_ENOUGH_POINT(HttpStatus.BAD_REQUEST, "포인트가 부족해요."),
    ITEM_NOT_OWNED(HttpStatus.FORBIDDEN, "구매하지 않은 상품은 적용할 수 없어요."),

    // ── 내 책장 / 완독 인증 ──
    REVIEW_TOO_SHORT(HttpStatus.BAD_REQUEST, "독후감은 최소 200자 이상 작성해야 완독 인증이 가능해요."),
    INVALID_COMPLETION_DATE(HttpStatus.BAD_REQUEST, "완독 날짜는 오늘 이후로 설정할 수 없어요."),
    ALREADY_COMPLETED(HttpStatus.CONFLICT, "이미 완독 인증한 책이에요."),
    ALREADY_ON_SHELF(HttpStatus.CONFLICT, "이미 책장에 있는 책이에요."),
    ALREADY_ARCHIVED(HttpStatus.CONFLICT, "보관함에 있는 책이에요. 보관함에서 책장으로 꺼내 주세요."),
    BOOKSHELF_NOT_FOUND(HttpStatus.NOT_FOUND, "책장을 찾을 수 없어요."),
    BOOKSHELF_LIMIT_REACHED(HttpStatus.CONFLICT, "책장은 최대 5개까지 만들 수 있어요."),
    LAST_BOOKSHELF(HttpStatus.CONFLICT, "마지막 책장은 삭제할 수 없어요."),
    BOOKSHELF_NAME_REQUIRED(HttpStatus.BAD_REQUEST, "책장 이름을 입력해 주세요."),
    SHELF_BOOK_NOT_FOUND(HttpStatus.NOT_FOUND, "책장에서 책을 찾을 수 없어요."),
    INVALID_SHELF_ORDER(HttpStatus.BAD_REQUEST, "책장 순서 정보가 올바르지 않아요. 새로고침 후 다시 시도해 주세요."),
    CERTIFIED_BOOK_LOCKED(HttpStatus.CONFLICT, "완독 인증한 책은 표지 색만 바꿀 수 있고, 삭제할 수 없어요."),

    BOOK_SEARCH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "도서 검색을 지금은 쓸 수 없어요. 직접 입력해 주세요."),

    // ── 커뮤니티 ──
    QUOTE_NOT_FOUND(HttpStatus.NOT_FOUND, "글을 찾을 수 없어요. 삭제됐을 수 있어요."),
    QUOTE_FORBIDDEN(HttpStatus.FORBIDDEN, "내가 쓴 글만 수정·삭제할 수 있어요."),
    INVALID_TAG(HttpStatus.BAD_REQUEST, "존재하지 않는 상황 태그예요."),
    CANNOT_REPORT_OWN_QUOTE(HttpStatus.BAD_REQUEST, "내가 쓴 글은 신고할 수 없어요."),
    CANNOT_BLOCK_SELF(HttpStatus.BAD_REQUEST, "나 자신은 차단할 수 없어요."),

    // ── AI 한 줄 작성 (Gemini) ──
    AI_SUGGESTION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI 작성을 지금은 쓸 수 없어요. 직접 적어 주세요."),
    AI_SUGGESTION_FAILED(HttpStatus.BAD_GATEWAY, "어울리는 문장을 만들지 못했어요. 잠시 후 다시 시도해 주세요."),
    AI_SUGGESTION_TOO_MANY(HttpStatus.TOO_MANY_REQUESTS, "AI 작성을 너무 자주 눌렀어요. 1분 뒤에 다시 시도해 주세요."),

    // ── 책 완독 테마 ──
    BOOK_THEME_NOT_FOUND(HttpStatus.NOT_FOUND, "책 완독 테마를 찾을 수 없어요."),
    BOOK_THEME_LOCKED(HttpStatus.FORBIDDEN, "상점에서 산 책 완독 테마만 적용할 수 있어요."),
    BOOK_THEME_NOT_CERTIFIED(HttpStatus.BAD_REQUEST, "완독 인증한 책의 테마만 살 수 있어요."),
    BOOK_THEME_ALREADY_PURCHASED(HttpStatus.CONFLICT, "이미 가지고 있는 책 테마예요."),
    BOOK_THEME_WITH_FRAME(HttpStatus.BAD_REQUEST, "테두리 장식과 책 완독 테마는 하나만 고를 수 있어요."),

    // 알림
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없어요."),

    // ── 랭킹 ──
    INVALID_RANKING_TYPE(HttpStatus.BAD_REQUEST, "랭킹 기준은 all, monthly, likes 중 하나여야 해요."),
    INVALID_RANKING_MONTH(HttpStatus.BAD_REQUEST, "월은 2026-11 처럼 yyyy-MM 형식으로 보내 주세요."),

    // ── 커뮤니티 검색 ──
    INVALID_SEARCH_TYPE(HttpStatus.BAD_REQUEST, "검색 기준은 BOOK_TITLE, AUTHOR, USER 중 하나여야 해요.");

    private final HttpStatus status;
    private final String message;
}
