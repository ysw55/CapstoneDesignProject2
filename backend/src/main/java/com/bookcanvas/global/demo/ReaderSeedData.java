package com.bookcanvas.global.demo;

import java.util.List;

/**
 * 실제 독서 커뮤니티 회원처럼 보이는 시연 계정 10명의 데이터 (로직은 {@link ReaderSeedInitializer}).
 *
 * <ul>
 *   <li>모두 이메일 + 공통 비밀번호 {@value #PASSWORD} 로 로그인할 수 있다 (README '시연 계정' 표와 맞출 것)</li>
 *   <li>책장 5~10권, 그중 2~3권은 완독 인증 (독후감 200자 이상, 권마다 다른 글)</li>
 *   <li>완독 날짜는 '몇 달 전 · 며칠' 로 적어 실행 시점 기준으로 이번 달 ~ 4달 전에 고르게 퍼진다 (월간 랭킹용)</li>
 *   <li>인기 책(데미안 · 불편한 편의점 · 아몬드 · 어린 왕자 · 사피엔스 등)은 여러 계정에 겹치게 둔다 (전체 · 월간 랭킹용)</li>
 * </ul>
 * 이메일은 예시용 도메인(example.com)이라 실제 사람에게 메일이 가지 않는다.
 */
final class ReaderSeedData {

    private ReaderSeedData() {
    }

    /** 10명 공통 비밀번호 (시연 · 테스트용) */
    static final String PASSWORD = "Test1234!";

    /**
     * @param background 프로필 배경색 (프론트 BACKGROUNDS 중 하나). null 이면 완독 인증 때 받은 기본 스킨 그대로
     * @param frame      상점에서 사서 다는 테두리 장식 코드 (포인트 차감). null 이면 없음
     */
    record Reader(String nickname, String email, String background, String frame, List<Shelf> shelf, List<Post> posts) {
    }

    /**
     * 책장의 책 한 권
     *
     * @param monthsAgo 완독한 달 (0 = 이번 달)
     * @param day       그 달의 며칠 (이번 달이면 오늘을 넘지 않게 맞춘다)
     * @param review    완독 인증 독후감. null 이면 책장에만 꽂은 책
     */
    record Shelf(String title, String author, int monthsAgo, int day, String review) {
        boolean certified() {
            return review != null;
        }
    }

    /** 커뮤니티 글 — 책 속 한 구절보다는 독자의 감상 한두 줄 */
    record Post(String title, String author, String tag, String content) {
    }

    // ── 책 (작가 표기는 기존 시연 데이터와 같게 맞춰 같은 책으로 묶이게 한다) ──
    private static final String[] DEMIAN = {"데미안", "헤르만 헤세"};
    private static final String[] ALMOND = {"아몬드", "손원평"};
    private static final String[] CONVENIENCE = {"불편한 편의점", "김호연"};
    private static final String[] PRINCE = {"어린 왕자", "앙투안 드 생텍쥐페리"};
    private static final String[] SAPIENS = {"사피엔스", "유발 하라리"};
    private static final String[] DALLERGUT = {"달러구트 꿈 백화점", "이미예"};
    private static final String[] NAMIYA = {"나미야 잡화점의 기적", "히가시노 게이고"};
    private static final String[] MARIGOLD = {"메리골드 마음 세탁소", "윤정은"};
    private static final String[] GUNS = {"총, 균, 쇠", "재레드 다이아몬드"};
    private static final String[] COSMOS = {"코스모스", "칼 세이건"};
    private static final String[] JUSTICE = {"정의란 무엇인가", "마이클 샌델"};
    private static final String[] MERIT = {"공정하다는 착각", "마이클 샌델"};
    private static final String[] NINETEEN = {"1984", "조지 오웰"};
    private static final String[] SPRING = {"침묵의 봄", "레이첼 카슨"};
    private static final String[] HUMAN_ACTS = {"소년이 온다", "한강"};
    private static final String[] FAREWELL = {"작별하지 않는다", "한강"};
    private static final String[] VEGETARIAN = {"채식주의자", "한강"};
    private static final String[] KIM_JIYOUNG = {"82년생 김지영", "조남주"};
    private static final String[] PACHINKO = {"파친코", "이민진"};
    private static final String[] HABITS = {"아주 작은 습관의 힘", "제임스 클리어"};
    private static final String[] ONE_THING = {"원씽", "게리 켈러 · 제이 파파산"};
    private static final String[] REVERSE = {"역행자", "자청"};
    private static final String[] FOCUS = {"도둑맞은 집중력", "요한 하리"};
    private static final String[] COURAGE = {"미움받을 용기", "기시미 이치로 · 고가 후미타케"};
    private static final String[] TEMPERATURE = {"언어의 온도", "이기주"};
    private static final String[] ALMOST_HARD = {"하마터면 열심히 살 뻔했다", "하완"};
    private static final String[] BE_MYSELF = {"나는 나로 살기로 했다", "김수현"};
    private static final String[] ZORBA = {"그리스인 조르바", "니코스 카잔차키스"};
    private static final String[] STRANGER = {"이방인", "알베르 카뮈"};
    private static final String[] OLD_MAN = {"노인과 바다", "어니스트 헤밍웨이"};
    private static final String[] GATSBY = {"위대한 개츠비", "F. 스콧 피츠제럴드"};
    private static final String[] MOMO = {"모모", "미하엘 엔데"};
    private static final String[] FRANKL = {"죽음의 수용소에서", "빅터 프랭클"};
    private static final String[] ALCHEMIST = {"연금술사", "파울로 코엘료"};
    private static final String[] HAIL_MARY = {"프로젝트 헤일메리", "앤디 위어"};
    private static final String[] LIGHT_SPEED = {"우리가 빛의 속도로 갈 수 없다면", "김초엽"};
    private static final String[] GREENHOUSE = {"지구 끝의 온실", "김초엽"};
    private static final String[] EXHALATION = {"숨", "테드 창"};
    private static final String[] SMALL_THINGS = {"이처럼 사소한 것들", "클레어 키건"};
    private static final String[] HARRY = {"해리 포터와 마법사의 돌", "J.K. 롤링"};

    private static Shelf book(String[] b, int monthsAgo, int day) {
        return new Shelf(b[0], b[1], monthsAgo, day, null);
    }

    private static Shelf certified(String[] b, int monthsAgo, int day, String review) {
        return new Shelf(b[0], b[1], monthsAgo, day, review);
    }

    private static Post post(String[] b, String tag, String content) {
        return new Post(b[0], b[1], tag, content);
    }

    private static final String COMFORT = "위로가 필요할 때";
    private static final String NEW_START = "새로운 시작 앞에서";
    private static final String HURRIED = "마음이 조급할 때";
    private static final String RISE_AGAIN = "다시 일어서고 싶을 때";
    private static final String DREAM = "꿈을 응원받고 싶을 때";
    private static final String REST = "여유가 필요할 때";
    private static final String LOVE = "사랑이 어려울 때";

    static final List<Reader> READERS = List.of(
            new Reader("책읽는민서", "minseo.book@example.com", "#EC4899", "BORDER_F472B6",
                    List.of(
                            certified(ALMOND, 0, 3, """
                                    감정을 잘 느끼지 못하는 윤재가 주인공이라는 설명을 듣고, 처음에는 차갑고 건조한 이야기일 거라고 생각했다. \
                                    그런데 읽을수록 이 책은 감정이 없는 사람이 아니라 감정을 배워 가는 사람에 대한 이야기였다. \
                                    곤이와 부딪치고 도라를 만나면서 윤재가 조금씩 달라지는 장면들이 참 좋았다. \
                                    나도 내 마음을 정확히 몰라서 답답했던 적이 많은데, 모르는 채로 천천히 알아 가도 괜찮다고 말해 주는 것 같았다. \
                                    다 읽고 나니 주변 사람들에게 오늘 기분이 어떤지 한 번 더 묻고 싶어졌다."""),
                            book(DEMIAN, 0, 5),
                            book(CONVENIENCE, 0, 7),
                            certified(DALLERGUT, 1, 18, """
                                    잠들기 전에 한 챕터씩 아껴 읽은 책이다. 꿈을 사고판다는 설정이 처음엔 동화 같았는데, \
                                    꿈을 고르는 손님들의 사연을 따라가다 보면 결국 다들 마음속에 하나씩 품고 있는 그리움과 불안에 대한 이야기라는 걸 알게 된다. \
                                    페니가 백화점에서 일하며 조금씩 자라는 모습도 사회 초년생인 나에게 많이 와닿았다. \
                                    무엇보다 좋은 꿈이든 나쁜 꿈이든 다 의미가 있다는 메시지가 오래 남았다. \
                                    요즘 잠을 설치는 날이 많았는데, 이 책 덕분에 밤이 조금 덜 무서워졌다."""),
                            book(PRINCE, 1, 2),
                            book(NAMIYA, 2, 20),
                            book(MARIGOLD, 3, 11)),
                    List.of(
                            post(ALMOND, COMFORT, "감정을 모른다던 윤재가 조금씩 마음을 배워 가는 걸 보면서, 서툴러도 괜찮다는 말을 들은 것 같았어요."),
                            post(DALLERGUT, REST, "잠들기 전에 한 챕터씩 아껴 읽었어요. 오늘 밤엔 어떤 꿈을 사게 될까 설레면서요."))),

            new Reader("지훈의서재", "jihoon.read@example.com", "#212529", "GOLD_RING",
                    List.of(
                            certified(SAPIENS, 0, 2, """
                                    인류의 역사를 이렇게 큰 그림으로 본 건 처음이었다. \
                                    특히 사람들이 돈이나 국가, 회사처럼 눈에 보이지 않는 이야기를 함께 믿기 때문에 거대한 협력이 가능했다는 설명이 인상 깊었다. \
                                    당연하다고 생각한 제도들이 사실은 우리가 합의한 허구라는 관점은 조금 불편하면서도 묘하게 자유로웠다. \
                                    농업혁명이 꼭 개인의 행복을 늘린 것은 아니라는 대목에서는 발전이라는 말을 다시 생각하게 됐다. \
                                    분량이 만만치 않았지만, 한 달 동안 출퇴근길마다 붙잡고 있을 만큼 흥미로웠다."""),
                            book(NINETEEN, 0, 8),
                            certified(GUNS, 1, 25, """
                                    왜 어떤 대륙의 사람들은 다른 대륙을 정복할 수 있었는지라는 질문에, 저자는 사람의 능력이 아니라 지리와 환경에서 답을 찾는다. \
                                    길들일 수 있는 동식물의 차이, 대륙이 동서로 뻗었는지 남북으로 뻗었는지 같은 요소가 문명의 속도를 바꿨다는 설명이 무척 설득력 있었다. \
                                    읽는 내내 내가 가진 편견들이 하나씩 깨지는 느낌이었다. \
                                    다소 반복되는 부분도 있지만, 그만큼 하나의 주장을 끈질기게 증명하려는 태도가 좋았다. \
                                    역사를 바라보는 기준을 하나 더 얻은 책이다."""),
                            book(MERIT, 1, 9),
                            certified(COSMOS, 2, 14, """
                                    과학책인데 이상하게 마음이 편안해지는 책이었다. \
                                    수십억 년의 우주 역사 속에서 지구와 인류가 차지하는 자리를 보고 있으면, 오늘 나를 괴롭히던 걱정들이 얼마나 작은지 실감하게 된다. \
                                    그렇다고 인간을 하찮게 그리지 않고, 우리 몸을 이루는 원소가 별에서 왔다는 이야기로 오히려 존재를 특별하게 느끼게 해 준다. \
                                    과학이 차갑고 딱딱하다는 생각을 완전히 바꿔 준 문장들이 많았다. \
                                    머리가 복잡한 날마다 아무 쪽이나 펼쳐 읽게 되는 책이 될 것 같다."""),
                            book(DEMIAN, 2, 3),
                            book(JUSTICE, 3, 5),
                            book(SPRING, 4, 22)),
                    List.of(
                            post(SAPIENS, NEW_START, "우리가 믿는 돈, 국가, 회사가 모두 함께 믿는 이야기라는 대목에서 한참 멈췄어요. 익숙한 것을 다시 보게 만드는 책이에요."),
                            post(COSMOS, HURRIED, "우주의 시간으로 보면 오늘의 조급함은 아주 작은 점이에요. 숨 고르고 싶을 때 다시 펼쳐요."))),

            new Reader("새벽세시독서", "seoyeon.dawn@example.com", "#8B5CF6", "DEMIAN",
                    List.of(
                            certified(HUMAN_ACTS, 0, 4, """
                                    쉽게 읽을 수 없는 책이라는 이야기를 많이 들었고, 실제로 몇 번이나 책을 덮었다가 다시 펼쳤다. \
                                    1980년 5월 광주에서 친구를 잃은 소년 동호와, 그날 이후를 살아가야 했던 사람들의 목소리가 한 장 한 장 무겁게 다가왔다. \
                                    그런데도 끝까지 읽을 수 있었던 건, 이 책이 고통을 전시하는 대신 기억하려는 마음으로 쓰였다는 게 느껴졌기 때문이다. \
                                    잊지 않는 것도 누군가를 지키는 방법이라는 걸 배웠다. \
                                    읽고 난 뒤 오랫동안 아무 말도 하고 싶지 않았다."""),
                            book(PACHINKO, 0, 9),
                            certified(FAREWELL, 1, 20, """
                                    제주 4·3을 다룬 소설이라는 것만 알고 읽기 시작했는데, 생각보다 훨씬 조용하고 깊은 이야기였다. \
                                    폭설 속에서 친구 인선의 부탁을 받고 제주로 향하는 경하의 여정이 꿈과 현실, 과거와 현재를 넘나들며 이어진다. \
                                    눈이 내리는 장면마다 숨을 죽이고 읽었다. \
                                    제목처럼 끝내 작별하지 않겠다는 마음, 사라진 사람들을 놓지 않으려는 마음이 사랑의 가장 끈질긴 모양처럼 느껴졌다. \
                                    문장이 아픈데도 이상하게 아름다워서, 다 읽고 나서 처음으로 돌아가 몇 페이지를 다시 읽었다."""),
                            book(ALMOND, 1, 3),
                            book(VEGETARIAN, 2, 8),
                            book(KIM_JIYOUNG, 3, 16)),
                    List.of(
                            post(HUMAN_ACTS, RISE_AGAIN, "읽는 내내 아팠지만, 잊지 않겠다는 마음이 결국 누군가를 지켜 준다는 걸 배웠어요."),
                            post(FAREWELL, LOVE, "끝내 작별하지 않겠다는 마음, 그게 사랑의 다른 이름 같았어요. 눈 내리는 장면들이 오래 남아요."))),

            // 프로필을 꾸미지 않은 사람 — 완독 인증 때 받은 기본 스킨 그대로
            new Reader("퇴근길한권", "dohyun.commute@example.com", null, null,
                    List.of(
                            certified(HABITS, 0, 1, """
                                    새해마다 거창한 목표를 세우고 2주를 못 넘기던 나에게 딱 필요한 책이었다. \
                                    목표보다 시스템이 중요하다는 말, 그리고 매일 1퍼센트씩만 나아져도 1년 뒤엔 큰 차이가 난다는 설명이 현실적으로 다가왔다. \
                                    특히 어떤 결과를 원하는지보다 어떤 사람이 되고 싶은지에서 출발하라는 정체성 중심의 습관 이야기가 인상 깊었다. \
                                    책을 읽고 나서 퇴근 후 스쿼트 열 개부터 시작했는데, 벌써 한 달 넘게 이어지고 있다. \
                                    작게 시작하는 게 결코 작은 일이 아니라는 걸 배웠다."""),
                            certified(FOCUS, 0, 6, """
                                    요즘 책 한 장을 집중해서 읽기 힘들었던 게 내 의지가 약해서라고만 생각했다. \
                                    이 책은 집중력이 무너진 이유를 개인의 게으름이 아니라 끊임없이 주의를 빼앗도록 설계된 기술과 환경, 부족한 수면 같은 구조적인 문제에서 찾는다. \
                                    읽으면서 위로도 됐지만, 동시에 그냥 넘길 문제가 아니라는 경각심도 생겼다. \
                                    저자가 직접 몇 달 동안 인터넷을 끊어 본 경험담도 흥미로웠다. \
                                    다 읽고 나서 잠들기 전 한 시간은 휴대폰을 다른 방에 두는 습관을 만들었다."""),
                            book(ONE_THING, 1, 12),
                            book(REVERSE, 1, 28),
                            certified(COURAGE, 2, 10, """
                                    철학자와 청년이 대화하는 형식이라 술술 읽혔지만, 내용은 결코 가볍지 않았다. \
                                    가장 오래 남은 건 과제의 분리라는 개념이다. \
                                    다른 사람이 나를 어떻게 평가할지는 그 사람의 과제이고, 나는 내 과제에만 집중하면 된다는 말이 처음엔 차갑게 들렸는데, 곱씹을수록 나를 자유롭게 해 주는 말이었다. \
                                    회사에서 늘 눈치를 보며 지치던 요즘, 미움받을 용기가 곧 나답게 살 용기라는 걸 깨달았다. \
                                    청년처럼 반박하고 싶은 부분도 있었지만, 그래서 더 생각할 거리가 많은 책이었다."""),
                            book(CONVENIENCE, 2, 24),
                            book(SAPIENS, 3, 2)),
                    List.of(
                            post(HABITS, NEW_START, "목표보다 시스템. 매일 1%만 나아지자는 말 덕분에 올해 처음으로 운동 기록을 30일 넘게 이어 가고 있어요."),
                            post(COURAGE, RISE_AGAIN, "남의 과제까지 떠안고 있던 저에게, 그건 내 과제가 아니라는 말이 해방처럼 느껴졌어요."))),

            new Reader("밑줄긋는여름", "yerin.underline@example.com", "#F59E0B", "BORDER_FBBF24",
                    List.of(
                            certified(TEMPERATURE, 0, 2, """
                                    짧은 글들이 모여 있어서 하루에 몇 편씩 천천히 읽었다. \
                                    버스에서 엿들은 대화, 병원에서 마주친 장면처럼 사소한 순간에서 말의 무게와 온도를 발견하는 시선이 따뜻했다. \
                                    무심코 던진 말이 누군가에게는 오래 남을 수 있다는 걸 알면서도 자주 잊고 사는데, 이 책을 읽는 동안 내가 했던 말들을 하나씩 돌아보게 됐다. \
                                    특히 위로는 말보다 들어 주는 데서 시작된다는 이야기가 좋았다. \
                                    다 읽고 나서 친구에게 오랜만에 길게 안부 문자를 보냈다."""),
                            book(PRINCE, 0, 8),
                            book(ALMOST_HARD, 1, 7),
                            book(CONVENIENCE, 1, 15),
                            certified(BE_MYSELF, 2, 19, """
                                    남들보다 늦은 것 같다는 조급함에 시달리던 때 이 책을 만났다. \
                                    타인의 기준에 맞추느라 정작 나를 돌보지 못했던 순간들을 짚어 주는 문장들에 여러 번 밑줄을 그었다. \
                                    무례한 사람에게 휘둘리지 않는 법, 모두에게 좋은 사람이 될 필요는 없다는 이야기가 특히 와닿았다. \
                                    그림과 함께 편하게 읽히지만, 가볍게 넘길 수 없는 질문들을 던진다. \
                                    나는 어떤 사람으로 살고 싶은지 노트에 적어 보는 계기가 되었고, 지금도 마음이 흔들릴 때마다 펼쳐 본다.""")),
                    List.of(
                            post(TEMPERATURE, REST, "말 한마디에도 온도가 있다는 걸 알고 나니, 오늘은 조금 더 따뜻하게 말하고 싶어졌어요."),
                            post(BE_MYSELF, COMFORT, "남들 속도에 맞추느라 지쳤던 날, 내 속도로 살아도 된다고 말해 준 책이에요."))),

            new Reader("문장수집가하늘", "haneul.quotes@example.com", "#2F6B4F", "GOLD_RING",
                    List.of(
                            certified(DEMIAN, 0, 1, """
                                    고등학생 때 숙제처럼 읽었을 때는 무슨 말인지 잘 몰랐는데, 서른이 넘어 다시 읽으니 문장마다 걸려 넘어졌다. \
                                    밝은 세계와 어두운 세계 사이에서 흔들리는 싱클레어의 모습이 꼭 지금의 나 같았다. \
                                    데미안은 답을 주는 사람이 아니라 스스로 답을 찾도록 등을 떠미는 사람이었다. \
                                    결국 나 자신에게로 가는 길은 누구도 대신 걸어 줄 수 없다는 사실이 두렵기도 했지만 이상하게 힘이 되었다. \
                                    앞으로도 인생의 갈림길마다 다시 꺼내 읽게 될 책이다."""),
                            certified(FRANKL, 0, 6, """
                                    저자가 직접 겪은 강제수용소의 기록이라 읽는 내내 마음이 무거웠다. \
                                    그런데 이 책이 오래 사랑받는 이유는 고통의 묘사가 아니라 그 안에서도 삶의 의미를 붙잡으려 했던 사람들의 이야기 때문인 것 같다. \
                                    모든 것을 빼앗겨도 주어진 상황에 어떤 태도를 취할지는 스스로 선택할 수 있다는 말이 가슴에 박혔다. \
                                    요즘 작은 일에도 쉽게 무너지던 나를 돌아보게 됐다. \
                                    뒷부분의 로고테라피 설명은 조금 어려웠지만, 삶이 내게 무엇을 묻고 있는지 생각해 보게 하는 소중한 책이었다."""),
                            certified(ZORBA, 1, 22, """
                                    머릿속으로만 세상을 살던 화자 옆에 온몸으로 삶을 사는 조르바가 나타나면서 이야기가 시작된다. \
                                    크레타의 바닷가에서 춤추고, 실패해도 크게 웃어 버리는 조르바를 보면서 나는 얼마나 많은 것을 계산하며 살고 있는지 돌아보게 됐다. \
                                    모든 장면에 동의할 수는 없었지만, 지금 이 순간을 온전히 사는 태도만큼은 오래 마음에 남았다. \
                                    책을 덮고 나서 미뤄 두었던 혼자 여행 계획을 다시 꺼냈다. \
                                    자유가 무엇인지 한 번쯤 진지하게 묻게 만드는 고전이다."""),
                            book(PRINCE, 1, 4),
                            book(STRANGER, 2, 6),
                            book(MOMO, 2, 27),
                            book(OLD_MAN, 3, 13),
                            book(ALCHEMIST, 3, 29),
                            book(GATSBY, 4, 9)),
                    List.of(
                            post(DEMIAN, NEW_START, "두 세계 사이에서 흔들리는 싱클레어가 꼭 지금의 저 같았어요. 알을 깨는 일은 결국 내가 해야 한다는 것."),
                            post(ZORBA, DREAM, "머릿속으로만 살던 화자 옆에서 온몸으로 사는 조르바. 오늘은 조금 덜 계산하고 더 살아 보고 싶어요."))),

            new Reader("SF덕후준호", "junho.sf@example.com", "#3B82F6", "BORDER_60A5FA",
                    List.of(
                            book(COSMOS, 0, 3),
                            certified(HAIL_MARY, 0, 5, """
                                    기억을 잃은 채 우주선에서 깨어난 주인공이 자기가 누구인지, 왜 여기 있는지를 하나씩 알아 가는 초반부터 손을 놓을 수 없었다. \
                                    위기가 올 때마다 과학적으로 차근차근 문제를 풀어 가는 과정이 정말 짜릿했다. \
                                    그리고 뜻밖의 존재 로키와 우정을 쌓아 가는 장면들은 이 책을 단순한 SF가 아니라 따뜻한 이야기로 만들어 준다. \
                                    말이 통하지 않는 상대와 조금씩 서로를 이해해 가는 모습에 몇 번이나 울컥했다. \
                                    다 읽고 나서 바로 친구에게 추천했을 만큼 올해 최고의 책이다."""),
                            certified(LIGHT_SPEED, 1, 11, """
                                    김초엽 작가의 단편들은 먼 우주와 미래를 배경으로 하지만, 결국 사람과 사람 사이의 거리에 대해 이야기한다. \
                                    표제작에서 떠나간 가족을 만나기 위해 오래된 우주 정거장에서 끝없이 기다리는 노인의 모습이 오래 잊히지 않는다. \
                                    과학 기술이 아무리 발전해도 모두를 구할 수는 없고, 누군가는 남겨진다는 사실이 아프게 다가왔다. \
                                    그런데도 이야기들은 체념이 아니라 이해와 연대 쪽으로 걸어간다. \
                                    SF를 어렵게만 생각하던 사람에게 가장 먼저 권하고 싶은 책이다."""),
                            book(GREENHOUSE, 1, 26),
                            book(EXHALATION, 2, 17),
                            book(NINETEEN, 3, 21)),
                    List.of(
                            post(HAIL_MARY, RISE_AGAIN, "혼자라고 생각한 우주 한가운데서 친구를 만나는 이야기. 과학으로 버티는 주인공 덕분에 저도 다시 해 볼 용기가 났어요."),
                            post(LIGHT_SPEED, LOVE, "닿을 수 없는 곳을 향해 끝까지 기다리는 마음이 이렇게 아름다울 수 있다니. SF인데 가장 사람 냄새 나는 책이에요."))),

            // 프로필을 꾸미지 않은 사람
            new Reader("느리게읽는사람", "sujin.slow@example.com", null, null,
                    List.of(
                            certified(MOMO, 0, 4, """
                                    어릴 때 읽었던 동화를 어른이 되어 다시 읽으니 전혀 다른 책이 되어 있었다. \
                                    회색 신사들이 사람들에게 시간을 아끼라며 사실은 시간을 빼앗아 가는 이야기가, 효율과 속도에 쫓기는 지금의 내 모습과 너무 닮아서 섬뜩했다. \
                                    무엇보다 모모가 가진 특별한 능력이 귀 기울여 들어 주는 것이라는 점이 좋았다. \
                                    길 청소부 베포가 한 번에 한 걸음씩만 생각한다는 이야기는 조급할 때마다 떠올리려고 메모해 두었다. \
                                    천천히 읽어서 더 좋았던 책이다."""),
                            certified(SMALL_THINGS, 1, 16, """
                                    아주 얇은 책이라 하루 만에 다 읽었는데, 마음은 며칠 동안 그 안에 머물러 있었다. \
                                    크리스마스를 앞둔 아일랜드의 작은 마을에서 석탄을 배달하는 빌 펄롱이 수녀원에서 본 장면을 외면할지 말지 고민하는 이야기다. \
                                    큰 사건 없이 조용히 흘러가는데도 한 문장 한 문장이 묵직하게 다가왔다. \
                                    모두가 침묵할 때 작은 선의를 행하는 것이 얼마나 어렵고 또 얼마나 중요한지 생각하게 됐다. \
                                    연말이 될 때마다 다시 꺼내 읽고 싶은 책이다."""),
                            book(DEMIAN, 1, 30),
                            book(PRINCE, 2, 1),
                            book(ALMOND, 3, 8)),
                    List.of(
                            post(MOMO, HURRIED, "회색 신사들에게 시간을 빼앗긴 건 어쩌면 나였을지도 몰라요. 오늘은 휴대폰을 내려놓고 천천히 걸었어요."),
                            post(SMALL_THINGS, COMFORT, "작은 친절 하나가 한 사람의 세상을 바꿀 수 있다는 것. 얇은 책인데 마음은 오래 무거워요."))),

            new Reader("책방고양이", "hyejin.cat@example.com", "#FDE68A", "BORDER_F87171",
                    List.of(
                            certified(CONVENIENCE, 0, 2, """
                                    서울 청파동의 작은 편의점에 기억을 잃은 노숙인 독고 씨가 야간 아르바이트로 들어오면서 시작되는 이야기다. \
                                    말은 어눌하지만 진심을 다하는 독고 씨 때문에 편의점을 찾는 손님들이 하나둘 달라지는 과정이 정말 따뜻했다. \
                                    각자의 사연을 가진 사람들이 서로에게 조금씩 기대는 모습에 웃다가 울다가를 반복했다. \
                                    다 읽고 나니 퇴근길에 들르던 동네 편의점이 조금 다르게 보였다. \
                                    힘든 하루를 보낸 사람에게 슬쩍 건네고 싶은 책이다."""),
                            book(DALLERGUT, 0, 7),
                            book(ALMOND, 0, 9),
                            certified(NAMIYA, 1, 5, """
                                    고민 상담 편지를 받아 주던 오래된 잡화점에서, 하룻밤 사이 과거와 현재가 편지로 이어진다는 설정이 무척 신선했다. \
                                    서로 다른 시대의 고민들이 하나씩 연결되면서 마지막에 퍼즐이 맞춰지는 순간 소름이 돋았다. \
                                    무엇보다 진지하게 고민을 들어 주는 누군가가 있다는 것만으로 사람이 다시 살아갈 힘을 얻는다는 메시지가 좋았다. \
                                    길을 잃은 것 같을 때 백지 같은 답장이 오히려 지도가 될 수 있다는 이야기가 오래 남는다. \
                                    주말 하루를 통째로 내주고 읽었다."""),
                            book(MARIGOLD, 1, 23),
                            book(HARRY, 2, 12),
                            book(PRINCE, 3, 27)),
                    List.of(
                            post(CONVENIENCE, COMFORT, "야간 알바 독고 씨의 서툰 다정함에 몇 번이나 웃다가 울었어요. 퇴근길 편의점이 다르게 보여요."),
                            post(NAMIYA, DREAM, "고민 편지에 정성껏 답해 주는 잡화점처럼, 누군가의 진심 어린 답장이 그리운 날 읽기 좋아요."))),

            new Reader("오늘의페이지", "taeyang.page@example.com", "#EF4444", null,
                    List.of(
                            book(COURAGE, 0, 4),
                            certified(DEMIAN, 0, 8, """
                                    회사를 그만두고 새로운 일을 시작하기 직전에 이 책을 다시 읽었다. \
                                    익숙하고 안전한 세계를 떠나지 않으면 새로운 나로 태어날 수 없다는 메시지가 지금의 나에게 하는 말처럼 들렸다. \
                                    싱클레어가 데미안과 에바 부인을 만나며 조금씩 자기 안의 목소리를 듣게 되는 과정이 좋았다. \
                                    문장이 어렵게 느껴지는 부분도 있었지만, 밑줄 그은 곳을 다시 읽을 때마다 새로운 의미가 생긴다. \
                                    두려움보다 설렘이 조금 더 커지는 데 도움을 준 책이다."""),
                            book(HABITS, 1, 3),
                            book(SAPIENS, 1, 14),
                            book(NINETEEN, 2, 9),
                            certified(PACHINKO, 2, 26, """
                                    일제강점기 부산 영도에서 시작해 일본으로 건너간 선자와 그 가족 4대의 이야기다. \
                                    분량이 길어 걱정했는데, 인물들의 삶에 빠져들어 며칠 만에 다 읽었다. \
                                    어디에서도 온전히 받아들여지지 못한 재일조선인들의 삶이 담담하게 그려져서 더 아프게 다가왔다. \
                                    역사가 그들을 외면해도 끝내 살아 내고 서로를 지키는 사람들의 모습에서 묘한 용기를 얻었다. \
                                    우리 할머니 세대의 삶을 처음으로 진지하게 상상해 보게 만든 책이다."""),
                            certified(ALCHEMIST, 3, 18, """
                                    양치기 산티아고가 꿈에서 본 보물을 찾아 사막을 건너는 이야기라 처음엔 단순한 우화처럼 느껴졌다. \
                                    그런데 여행 중에 만나는 사람들과 겪는 실패들이 하나같이 지금 내 삶의 장면들과 겹쳐 보였다. \
                                    무언가를 간절히 원할 때 세상이 그것을 이루도록 돕는다는 말이 예전엔 막연한 희망처럼 들렸는데, 이번에는 계속 걸어가는 사람에게만 해당하는 말이라는 걸 알게 됐다. \
                                    표지를 읽는 법을 배우라는 이야기도 오래 남았다. \
                                    마음이 지칠 때 가볍게 다시 펼쳐 보기 좋은 책이다."""),
                            book(CONVENIENCE, 4, 6),
                            book(HUMAN_ACTS, 4, 20),
                            book(OLD_MAN, 4, 28)),
                    List.of(
                            post(DEMIAN, DREAM, "나 자신에게로 가는 길을 찾는 게 가장 어렵고 중요하다는 걸, 서른이 넘어 다시 읽고서야 알았어요."),
                            post(PACHINKO, RISE_AGAIN, "역사가 등을 돌려도 꿋꿋이 살아 낸 선자의 가족 이야기. 무너져도 끝내 살아 내는 사람들 덕분에 힘을 얻었어요.")))
    );

    /**
     * 시드 글끼리 주고받는 댓글 — {작성자 이메일, 글을 쓴 사람 이메일, 그 사람 글 순번(0부터), 내용}
     */
    static final List<String[]> COMMENTS = List.of(
            new String[]{"minseo.book@example.com", "hyejin.cat@example.com", "0", "저도 독고 씨 장면에서 울었어요. 퇴근길에 다시 읽고 싶네요."},
            new String[]{"sujin.slow@example.com", "haneul.quotes@example.com", "0", "서른 넘어 다시 읽은 데미안은 정말 다른 책이었어요. 공감해요."},
            new String[]{"jihoon.read@example.com", "junho.sf@example.com", "0", "헤일메리 저도 올해 최고였어요! 로키 나올 때부터 못 멈췄어요."},
            new String[]{"dohyun.commute@example.com", "sujin.slow@example.com", "0", "저도 회색 신사들한테 시간 많이 뺏기고 사는 중이에요. 오늘은 천천히 걸어 볼게요."},
            new String[]{"yerin.underline@example.com", "seoyeon.dawn@example.com", "1", "작별하지 않는다는 마음이 사랑이라는 말, 오래 남을 것 같아요."},
            new String[]{"taeyang.page@example.com", "dohyun.commute@example.com", "0", "1% 이야기 저도 좋아해요. 저는 아침 독서 10분부터 시작했어요."},
            new String[]{"haneul.quotes@example.com", "minseo.book@example.com", "0", "서툴러도 괜찮다는 말, 윤재한테도 우리한테도 필요한 말이네요."}
    );

    /** 시드 글의 좋아요 수 (글 순서대로 돌려 쓴다) — 추천 수 랭킹이 고르게 갈리도록 0~9 사이로 섞음 */
    static final int[] LIKE_COUNTS = {8, 3, 6, 2, 7, 4, 5, 1, 9, 3, 6, 2, 4, 7, 5, 3, 8, 2, 6, 4};
}
