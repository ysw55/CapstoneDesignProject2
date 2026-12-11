# 📖 흔적

> 책을 읽고 마음에 남은 한 문장을 기록하고 나누는 **독서 기록 · 문장 큐레이션 커뮤니티**

화이트 · 블랙 · 딥그린(`#1B4D3E`) 테마의 모바일 우선(최대 폭 430px) 웹앱입니다. 추후 웹뷰로 감싸 하이브리드 앱으로 출시할 예정입니다.

| 탭 | 기능 |
|---|---|
| **커뮤니티** | 인상 깊은 문장 + 상황 태그(💧 위로가 필요할 때 등) 피드, 좋아요 · 댓글, 내 글 수정 · 삭제 |
| **랭킹** | 이달의 추천 도서, 주간 베스트 문장 *(현재 샘플 데이터)* |
| **내 책장** | 완독한 책을 서재처럼 진열, **완독 인증**(독후감 200자 이상) 시 ✓ 배지 + 50P + 프로필 스킨. 내 글이 받은 좋아요 1개당 1P |
| **프로필** | 포인트 · 보상 스킨 · 설정(로그인, 비밀번호 변경, 다크 모드, 알림) |

---

## 🛠 기술 스택

| 구분 | 사용 기술 |
|---|---|
| Backend | **Java 17**, **Spring Boot 3.3.5**, Spring Security + JWT(jjwt 0.12), Spring Data JPA(Hibernate 6), Bean Validation, Lombok |
| Database | **MySQL 8.0** (테스트는 H2 인메모리) |
| Frontend | **React 18**, **Vite 5**, React Router 6, styled-components 6, lucide-react |
| Build | Maven 3.9+, Node.js 20+ / npm 10+ |

---

## 📁 폴더 구조

```
capstone-design/
├─ backend/                        # Spring Boot
│  ├─ pom.xml                         # 백엔드 Maven 설정
│  ├─ application-local.example.yml   # 로컬 비밀 설정 예시 (복사해서 application-local.yml 로 사용)
│  ├─ src/main/java/com/bookcanvas/
│  │  ├─ domain/
│  │  │  ├─ user/     # 회원가입·로그인·JWT·비밀번호 변경·시연용 간편 로그인
│  │  │  ├─ book/     # 내 책장, 완독 인증
│  │  │  ├─ quote/    # 커뮤니티 글, 좋아요, 댓글
│  │  │  └─ tag/      # 상황 태그
│  │  └─ global/      # 보안 설정, 공통 예외 처리, 시연용 샘플 데이터
│  ├─ src/main/resources/application.yml
│  └─ src/test/                       # 단위 · 통합 테스트 (H2)
├─ database/
│  └─ schema.sql                   # DB 스키마 (테이블 구조만, 데이터 없음)
├─ deploy/                         # 오라클 클라우드 배포 (docker compose · Caddy)
└─ frontend/                       # React + Vite (android/ = Capacitor 안드로이드 앱)
   └─ src/
      ├─ api/         # 백엔드 API 호출 (JWT 자동 첨부)
      ├─ context/     # 로그인 상태, 피드 · 책장 데이터
      ├─ pages/       # 탭 화면, 글쓰기 · 책장 · 완독 인증 폼
      └─ components/
```

---

## ✅ 실행 전 준비사항

### 1. 설치

- **JDK 17 이상** — `java -version`
- **Maven 3.9 이상** — `mvn -v`
- **Node.js 20 이상** — `node -v`
- **MySQL 8.0** — `localhost:3306` 에서 실행 중이어야 합니다

### 2. MySQL 데이터베이스

서버를 처음 실행할 때 `bookcanvas` DB가 **자동으로 생성**됩니다(`createDatabaseIfNotExist=true`).
직접 만들어 두고 싶다면 MySQL 에서 아래를 실행하세요.

```sql
CREATE DATABASE IF NOT EXISTS bookcanvas
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

> 테이블은 JPA가 자동으로 만듭니다(`ddl-auto: update`). SQL 스크립트를 따로 실행할 필요가 없습니다.
> 테이블 구조만 보고 싶거나 직접 만들고 싶다면 [`database/schema.sql`](database/schema.sql) 을 쓰세요 (16개 테이블, 데이터 없음):
> `mysql -u root -p bookcanvas < database/schema.sql`

### 3. 비밀 설정 파일 만들기 ⚠️ 필수

DB 비밀번호와 JWT 키는 GitHub 에 올리지 않습니다. `backend/` 폴더에서 예시 파일을 복사한 뒤 **내 값으로 수정**하세요.

```bash
cd backend
# Windows
copy application-local.example.yml application-local.yml
# macOS / Linux
cp application-local.example.yml application-local.yml
```

```yaml
# application-local.yml
DB_PASSWORD: 내-MySQL-비밀번호
JWT_SECRET: Base64로-인코딩된-32바이트-이상-무작위-값
```

JWT 키 만드는 법:

```powershell
# Windows PowerShell
[Convert]::ToBase64String((1..32 | % { Get-Random -Max 256 }))
```
```bash
# macOS / Linux
openssl rand -base64 32
```

> `application-local.yml` 은 `.gitignore` 에 등록되어 있어 커밋되지 않습니다. 같은 이름의 **환경 변수**(`DB_PASSWORD`, `JWT_SECRET`)로 넘겨도 됩니다.

### 4. 도서 검색 키 (선택)

책 추가 화면(`+` 버튼)의 **책 검색**은 [예스24 Open API](https://developers.yes24.com)를 씁니다. 검색한 책은 **앞표지 · 책등 이미지**와 예스24 상품 링크가 함께 저장됩니다.
키가 없으면 검색만 꺼지고 **직접 입력**은 그대로 됩니다.

1. [예스24 개발자센터](https://developers.yes24.com)에서 예스24 계정으로 로그인 → **API Key 신청하기** (즉시 발급, 계정당 1개)
2. `application-local.yml` 에 한 줄 추가 (또는 환경 변수 `YES24_API_KEY`)

```yaml
YES24_API_KEY: 발급받은-API-Key
```

서버를 다시 실행하면 적용됩니다.

> **예스24 이용 조건** ([FAQ](https://developers.yes24.com/support/faq)): 책 정보가 보이는 화면에 **예스24 출처 표기**와 **예스24 상품 페이지 링크**를 둬야 하고(검색 결과·책 상세에 반영돼 있습니다),
> API Key 는 서버에서만 호출하며(브라우저에 노출하지 않음), 전체 도서 정보를 모아 자체 DB 로 축적하거나 재배포하면 안 됩니다. 이 앱은 사용자가 고른 책만 저장합니다.

### 5. AI 작성 키 (선택)

글쓰기 화면의 **AI 작성** 버튼은 [Google Gemini API](https://ai.google.dev)로 고른 책과 상황 태그에 어울리는 한 줄을 만들어 줍니다.
키가 없으면 이 버튼만 "지금은 쓸 수 없어요" 안내를 띄우고, 나머지 기능은 그대로 됩니다.

1. [Google AI Studio](https://aistudio.google.com/apikey)에서 **Create API key**
2. `application-local.yml` 에 추가 (또는 환경 변수 `GEMINI_API_KEY`, 모델을 바꿀 때만 `GEMINI_MODEL`)

```yaml
GEMINI_API_KEY: 발급받은-API-Key
# GEMINI_MODEL: gemini-2.5-flash   # 기본값
```

키는 서버에서만 쓰고 브라우저에 노출하지 않습니다. 한 사용자당 1분에 10번까지 부를 수 있습니다.

같은 키로 **책 완독 테마**도 만듭니다. 어떤 책을 처음 완독 인증한 사람 때 책마다 **한 번** 만들어 저장하고,
같은 책을 완독한 다른 사람은 AI 호출 없이 그 테마를 함께 씁니다(ISBN, 없으면 제목 + 저자로 같은 책 판단).

- **표지 분석** (`BOOK_THEME_MODEL`, 기본 `gemini-3.5-flash`, 무료 키 가능): 예스24 표지(XL)를 보고 글자 · 띠지를 피해
  배너로 잘라 쓸 가로 띠와 아바타 테두리에 깔 부분, 표지 색, 제목 글꼴(명조/고딕) · 색, 테두리 장식을 JSON 으로 정합니다.
  화면은 실제 표지 그림을 그 위치로 잘라 배너 · 테두리를 만들고 책 제목을 얹습니다.
- **배너 그림** (`BOOK_THEME_IMAGE_MODEL`, 기본 `gemini-2.5-flash-image`): 표지 그림체를 이어 그린 넓은 배너를 그려 저장합니다.
  Gemini 그림 모델은 **무료 등급 한도가 0** 이라 결제를 연결한 키에서만 그려지고, 그 전에는 표지를 잘라 씁니다. 비우면 끔.
- AI 는 숫자 · 색 · 정해진 이름(JSON)만 정하고 그림은 앱이 그리므로 화면에 AI 마크업이 들어가지 않습니다.
- 완독 인증은 AI 를 기다리지 않습니다: 기본 테마가 바로 열리고 AI 작업은 백그라운드에서 진행되며, 프로필 꾸미기 화면이 잠시 뒤 자동으로 바뀝니다.
- 실패하면 기본 테마로 남고 백그라운드에서 다시 시도합니다(10초에 한 권, 책당 최대 3번, 실패하면 1분~30분 쉬기).
  호출 한도 초과(429)는 시도 횟수로 세지 않고 1시간 쉽니다. 끄려면 `BOOK_THEME_UPGRADE_ENABLED=false`.
- 표지가 없는 책은 [도서 검색 키](#4-도서-검색-키-선택)로 예스24 책 정보를 연결하면 다음 AI 작업부터 표지를 씁니다.

---

## ▶️ 실행 방법

### 백엔드 (http://localhost:8080)

```bash
# backend 폴더에서 실행 (application-local.yml 을 찾는 기준 위치)
cd backend
mvn spring-boot:run
```

로그에 `Started BookCanvasApplication` 이 보이면 성공입니다. 처음 실행하면 시연용 샘플 데이터(사용자 · 피드 · 책장)가 자동으로 들어갑니다.

### 프론트엔드 (http://localhost:5173)

```bash
cd frontend
npm install      # 처음 한 번
npm run dev
```

브라우저에서 **http://localhost:5173** 접속 → 개발자 도구에서 모바일 화면(예: iPhone 14)으로 보면 실제 앱처럼 보입니다.

> 개발 서버는 `/api` 요청을 백엔드(8080)로 프록시하므로 CORS 설정 없이 동작합니다. **백엔드를 먼저 실행**하세요.

### 테스트

```bash
cd backend
mvn test        # 백엔드 단위 · 통합 테스트 (H2 사용, MySQL 불필요)
```

---

## 🎬 시연 가이드

### 시연용 간편 로그인 (카카오 · 구글)

설정 · 프로필 · 로그인 화면의 **카카오 / Google 버튼**을 누르면 바로 로그인됩니다.

| 버튼 | 로그인되는 계정 | 미리 준비된 데이터 |
|---|---|---|
| 카카오 | `moonreader_` | 책장 6권 (완독 인증 3권), 300P, 커뮤니티 글 1개 |
| Google | `구글독자` | 책장 2권 (완독 인증 1권), 50P |

> ⚠️ **실제 카카오/구글 OAuth 가 아닙니다.** 발표 시연을 위해 서버에 준비된 고정 계정으로 로그인합니다.
> 실서비스 배포 시에는 환경 변수 `DEMO_LOGIN_ENABLED=false` 로 꺼야 합니다.

### 추천 시연 순서

1. 비로그인 상태로 커뮤니티 피드 둘러보기 → 좋아요를 누르면 로그인 안내
2. **카카오** 로그인 → 내 책장(✓ 배지 3개) · 프로필(300P) 확인
3. 피드에서 좋아요 · 댓글 → 새로고침해도 유지 (MySQL 저장)
4. 기록하기 → **완독 인증** → 독후감 200자 미만이면 버튼 비활성, 200자 이상 작성 후 인증 → +50P
5. 로그아웃 → **Google** 로그인 → 다른 계정의 책장으로 바뀌는 것 확인
6. 이메일 회원가입 → 설정 → **비밀번호 변경**

### 기타 샘플 계정

커뮤니티 글을 쓴 샘플 사용자(`dawn@demo.bookcanvas.app` 등 5명)는 이메일 로그인으로도 들어갈 수 있습니다. 비밀번호: `demo1234`

### 시연 계정 (실제 회원형 10명)

실제 독서 커뮤니티 회원처럼 꾸민 계정입니다. 로그인 화면에서 **이메일 + 비밀번호**로 바로 들어갈 수 있습니다.
**공통 비밀번호: `Test1234!`**

| 이메일 | 비밀번호 | 닉네임 | 취향 | 책장 (완독 인증) | 프로필 |
|---|---|---|---|---|---|
| `minseo.book@example.com` | `Test1234!` | 책읽는민서 | 감성 소설 | 7권 (2권) | 핑크 배경 · 단색 링 |
| `jihoon.read@example.com` | `Test1234!` | 지훈의서재 | 인문 · 과학 | 8권 (3권) | 블랙 배경 · 골드 링 |
| `seoyeon.dawn@example.com` | `Test1234!` | 새벽세시독서 | 한국 문학 | 6권 (2권) | 보라 배경 · 데미안 테두리 |
| `dohyun.commute@example.com` | `Test1234!` | 퇴근길한권 | 자기계발 | 7권 (3권) | 기본 (완독 보상 스킨) |
| `yerin.underline@example.com` | `Test1234!` | 밑줄긋는여름 | 에세이 | 5권 (2권) | 주황 배경 · 단색 링 |
| `haneul.quotes@example.com` | `Test1234!` | 문장수집가하늘 | 고전 | 9권 (3권) | 그린 배경 · 골드 링 |
| `junho.sf@example.com` | `Test1234!` | SF덕후준호 | SF | 6권 (2권) | 파랑 배경 · 단색 링 |
| `sujin.slow@example.com` | `Test1234!` | 느리게읽는사람 | 잔잔한 소설 | 5권 (2권) | 기본 (완독 보상 스킨) |
| `hyejin.cat@example.com` | `Test1234!` | 책방고양이 | 힐링 소설 | 7권 (2권) | 노랑 배경 · 단색 링 |
| `taeyang.page@example.com` | `Test1234!` | 오늘의페이지 | 이것저것 | 10권 (3권) | 빨강 배경 |

- 완독 인증은 실제 API 와 같은 경로로 넣어서 독후감은 모두 200자 이상이고, 인증 1권당 50P 와 서로 누른 좋아요 1개당 1P 가 쌓인 뒤 상점에서 산 테두리 값만큼 빠져 있습니다.
- 완독 날짜는 이번 달 ~ 4달 전에 퍼져 있고, 데미안 · 불편한 편의점 · 어린 왕자 · 아몬드 등은 여러 계정이 함께 읽어 **랭킹(전체 · 월간 · 추천 수)** 이 채워집니다.
- 계정마다 커뮤니티 글 2개, 서로 누른 좋아요 · 댓글이 있습니다.
- 서버를 다시 켜도 중복으로 쌓이지 않습니다(이메일이 이미 있으면 그 계정은 건너뜀). 데이터는 `global/demo/ReaderSeedData.java` 에 있습니다.
- `example.com` 은 예시용 도메인이라 실제 메일이 가지 않습니다. **배포 시 `DEMO_SEED_ENABLED=false`** 로 꺼 주세요.

### 샘플 데이터 초기화

```sql
DROP DATABASE bookcanvas;
```
그다음 백엔드를 다시 실행하면 DB가 새로 생성되고 샘플 데이터가 다시 들어갑니다.

---

## 🔌 주요 API

| Method | URL | 설명 | 인증 |
|---|---|---|---|
| POST | `/api/auth/signup` | 회원가입 (토큰 발급) | - |
| POST | `/api/auth/login` | 로그인 | - |
| POST | `/api/auth/demo-login` | 시연용 카카오/구글 로그인 `{ "provider": "kakao" }` | - |
| GET | `/api/auth/me` | 내 정보 | JWT |
| POST | `/api/auth/password` | 비밀번호 변경 | JWT |
| POST | `/api/auth/withdraw` | 회원탈퇴 (이메일 계정은 `password` 필요) — 계정·글·댓글·책장 삭제 | JWT |
| GET | `/api/books/completions` | 내 책장 | JWT |
| POST / PUT / DELETE | `/api/books/completions[/{id}]` | 책장 추가 · 수정 · 삭제 | JWT |
| GET | `/api/books/search?q=&page=` | 도서 검색 (예스24 국내도서, 10권씩). 키가 없으면 503 `BOOK_SEARCH_UNAVAILABLE` | JWT |
| GET / POST | `/api/books/shelves` | 책장 목록 · 책장 만들기 (최대 5개, 이름 비우면 "책장 N") | JWT |
| PUT / DELETE | `/api/books/shelves/{id}` | 책장 이름 바꾸기 · 삭제 (책은 첫 번째 책장으로 이동, 마지막 책장은 삭제 불가) | JWT |
| PUT | `/api/books/completions/{id}/shelf` | 책을 다른 책장으로 옮기기 `{ "shelfId": 2 }` | JWT |
| POST / DELETE | `/api/books/completions/{id}/archive` | 보관함으로 옮기기 · 책장으로 꺼내기 (인증한 책도 가능, 기록·포인트 유지) | JWT |
| PUT | `/api/books/completions/order` | 책장 순서 저장 `{ "shelfId": 2, "completionIds": [그 책장 책 id를 원하는 순서로] }` | JWT |
| POST | `/api/books/completion` | 완독 인증 (독후감 200자 이상, +50P). 인증한 책이 상점에 테마 상품으로 올라감 | JWT |
| GET | `/api/books/completions/themes` | 내가 **상점에서 산** 책 완독 테마 (최근 인증 순, `generating` = AI 가 만드는 중) | JWT |
| GET | `/api/shop` | 상점: 내가 완독 인증한 책마다 표지 테마 상품 (`price`, `purchased`, `themeReady` = 이미 만들어진 테마) | JWT |
| POST | `/api/shop/books/{bookCompletionId}/purchase` | 표지 테마를 100P 로 구매 → `{ user, theme }`. 처음 사는 책만 AI 생성, 이미 있으면 바로 지급 (남의 책 404 · 인증 전 400 · 이미 삼 409 · 포인트 부족 400) | JWT |
| GET | `/api/book-themes/{id}/banner` | AI 배너 그림 (JPEG, 테마의 `bannerImageUrl`) | - |
| PUT | `/api/auth/profile-skin` | 프로필 꾸미기 (`profileBackgroundColor`, `profileImage`, `profileFrame`, `bookThemeId`). 인증 안 한 책 테마 403 `BOOK_THEME_LOCKED`, 테두리 장식과 함께 400 `BOOK_THEME_WITH_FRAME` | JWT |
| GET | `/api/quotes` | 커뮤니티 피드 | 선택 |
| POST / PUT / DELETE | `/api/quotes[/{id}]` | 글쓰기 · 수정 · 삭제 | JWT |
| POST | `/api/quotes/ai-suggestion` | AI 한 줄 작성 (`bookTitle`, `author?`, `tagLabel` → `suggestion`, 저장 안 함). 1분 10회 초과 429, 키 없음 503 | JWT |
| GET | `/api/quotes/{id}` | 글 하나 (알림에서 열 때, 지워졌으면 404) | 선택 |
| POST / DELETE | `/api/quotes/{id}/like` | 좋아요 · 취소. 남의 글이면 글쓴이 +1P / 취소하면 -1P | JWT |
| POST / DELETE | `/api/quotes/{id}/bookmark` | 북마크(저장) · 취소 | JWT |
| GET | `/api/quotes/me` | 내가 올린 글 (최신순, 비공개 포함, 피드와 같은 모양, `?page=&size=`) | JWT |
| GET | `/api/quotes/me/liked` · `/api/quotes/me/bookmarked` | 내가 좋아요 · 저장한 문장 (최근에 누른 순, `?page=&size=`) | JWT |
| GET / POST | `/api/quotes/{id}/comments` | 댓글 조회 · 작성 | 조회는 공개 |
| POST | `/api/quotes/{id}/report` | 글 신고 (`reason`: SPAM · ABUSE · ADULT · COPYRIGHT · OTHER) — 신고한 글은 내 피드에서 숨김 | JWT |
| POST / DELETE | `/api/users/{id}/block` | 사용자 차단 · 해제 — 차단한 사람의 글·댓글이 내게 안 보임 | JWT |
| GET | `/api/users/me/blocks` | 내가 차단한 사용자 | JWT |
| GET | `/api/users/{userId}/profile` | 다른 사람 프로필 카드 (닉네임 · 스킨 · 책 완독 테마 · 책 수 · 글 수, `mine`). 없음 · 탈퇴 · 서로 차단 404 | 선택 |
| GET | `/api/users/{userId}/books` | 다른 사람 공개 책장 `{ shelves, books }` (보관함 제외, 읽기 전용) | 선택 |
| GET | `/api/users/{userId}/quotes` | 다른 사람이 남긴 글 (최신순, 좋아요 · 저장은 보는 사람 기준, `?page=&size=`) | 선택 |
| GET | `/api/notifications` | 내 알림 최신순 50건 (공지 `SYSTEM` + 내 글의 `LIKE` · `BOOKMARK` · `COMMENT`) | JWT |
| GET | `/api/notifications/unread-count` | 읽지 않은 알림 수 `{ unreadCount }` | JWT |
| PUT | `/api/notifications/{id}/read` · `/api/notifications/read-all` | 하나 · 모두 읽음 (남의 알림은 404) | JWT |
| PUT | `/api/auth/settings` | 알림 설정 `{ notificationEnabled, serviceNotificationEnabled }` (보낸 값만 바뀜, `/me` 에 포함) | JWT |

인증이 필요한 요청에는 `Authorization: Bearer <accessToken>` 헤더를 붙입니다. 에러는 `{ status, code, message, fieldErrors }` 형식으로 응답합니다.

---

## 🧯 문제 해결

| 증상 | 해결 |
|---|---|
| `Could not resolve placeholder 'DB_PASSWORD'` 또는 `'JWT_SECRET'` | `backend/` 에 `application-local.yml` 이 없거나, `backend/` 가 아닌 곳에서 실행함 → [비밀 설정 파일 만들기](#3-비밀-설정-파일-만들기-️-필수) |
| `Access denied for user 'root'@'localhost'` | `application-local.yml` 의 `DB_PASSWORD` 확인 |
| `Unknown column 'RESERVED' in 'WHERE'` | 3306 포트에 MySQL 이 아닌 **MariaDB** 가 떠 있음 → MariaDB 서비스를 끄고 MySQL 8.0 을 3306 에서 실행 |
| 프론트에서 "서버에 연결할 수 없어요" | 백엔드(8080)가 실행 중인지 확인 |
| VS Code 에 Java 빨간 줄이 수백 개 | `Ctrl+Shift+P` → `Java: Clean Java Language Server Workspace` → `Restart and delete` (Maven 빌드는 정상인데 IDE 캐시만 오래된 경우) |

---

## 🔐 보안 메모

- 비밀번호는 BCrypt 로 암호화해 저장하고, 인증은 서버에 세션을 두지 않는 JWT(24시간) 방식입니다.
- `application-local.yml`, `.env` 는 커밋하지 마세요. 실수로 올렸다면 해당 비밀번호와 JWT 키를 **즉시 변경**하세요.
- 배포 전 체크: `DEMO_LOGIN_ENABLED=false`, `DEMO_SEED_ENABLED=false`, `ddl-auto: validate`
