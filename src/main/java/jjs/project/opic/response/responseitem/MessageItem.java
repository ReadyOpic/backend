package jjs.project.opic.response.responseitem;

// 응답 메시지 모음
public class MessageItem {

    // Exam
    public static final String CREATED_EXAM = "SUCCESS - 시험 회차 생성 및 문제 출제 성공";
    public static final String ACCEPTED_ANSWER = "SUCCESS - 답변 녹음 업로드 성공 (분석 진행 중)";
    public static final String COMPLETE_EXAM = "SUCCESS - 시험 종료 및 종합 피드백 생성 성공";
    public static final String READ_FEEDBACK = "SUCCESS - 회차 피드백 조회 성공";
    public static final String READ_ANSWER_FEEDBACK = "SUCCESS - 문제별 피드백 조회 성공";
    public static final String READ_UNFINISHED_EXAM = "SUCCESS - 끝내지 않은 회차 조회 성공";
    public static final String READ_TOPICS = "SUCCESS - 연습 주제 목록 조회 성공";
    public static final String DELETE_UNFINISHED_EXAM = "SUCCESS - 끝내지 않은 회차 삭제 성공";

    // History
    public static final String READ_HISTORY = "SUCCESS - 회차 목록 조회 성공";
    public static final String READ_EXAM = "SUCCESS - 회차 상세 조회 성공";

    // MistakeNote
    public static final String READ_MISTAKE_NOTES = "SUCCESS - 오답노트 목록 조회 성공";
    public static final String REVIEW_MISTAKE_NOTE = "SUCCESS - 오답노트 복습 기록 성공";
    public static final String MEMORIZE_MISTAKE_NOTE = "SUCCESS - 오답노트 외움 처리 성공";

    // Sentence
    public static final String CREATED_SENTENCES = "SUCCESS - 문장 연습 예문 생성 성공";
    public static final String READ_SENTENCE_FEEDBACK = "SUCCESS - 문장 연습 단어별 피드백 생성 성공";
    public static final String READ_SENTENCE_PRACTICES = "SUCCESS - 문장 연습 목록 조회 성공";
    public static final String READ_SENTENCE_PRACTICE = "SUCCESS - 문장 연습 상세 조회 성공";

    // Auth / User
    public static final String REISSUE_SUCCESS = "SUCCESS - JWT Access Token 재발급 성공";
    public static final String LOGOUT_SUCCESS = "SUCCESS - 로그아웃 성공";
    public static final String READ_USER = "SUCCESS - 로그인 사용자 정보 조회 성공";

    // 실패
    public static final String BAD_REQUEST = "ERROR - 잘못된 요청";
    public static final String UNAUTHORIZED = "ERROR - 로그인이 필요합니다";
    public static final String TOKEN_ERROR = "ERROR - 잘못된 JWT 토큰";
    public static final String TOKEN_EXPIRED = "ERROR - JWT 토큰 만료";
    public static final String FORBIDDEN = "ERROR - 접근 권한이 없습니다";
    public static final String NOT_FOUND = "ERROR - 대상을 찾을 수 없음";
    public static final String CONTENT_TOO_LARGE = "ERROR - 녹음 파일이 너무 큼";
    public static final String GEMINI_ERROR = "ERROR - Gemini 호출 실패";
    public static final String INTERNAL_SERVER_ERROR = "ERROR - 서버 내부 오류";

    private MessageItem() {
    }
}
