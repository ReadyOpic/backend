package jjs.project.opic.service;

import io.jsonwebtoken.JwtException;
import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.domain.enums.SocialType;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.AuthDto;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.support.TestLogin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

// 예상 밖의 입력과 상황: 이상한 Gemini 응답, 빈 값, 동시 업로드, 분석 대기열이 가득 참, 없어진 주제
@SpringBootTest(properties = "exam.analysis-poll-interval-ms=50")
class UnexpectedInputTest {

    @Autowired ExamService examService;
    @Autowired HistoryService historyService;
    @Autowired AuthService authService;
    @Autowired TokenProvider tokenProvider;
    @Autowired UserRepository userRepository;
    @Autowired AnswerRepository answerRepository;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired AnswerAnalysisService answerAnalysisService;
    @MockitoSpyBean(name = "analysisExecutor") Executor analysisExecutor;
    @MockitoBean GeminiService geminiService;

    private User user;

    @BeforeEach
    void setUp() {
        user = TestLogin.loginAsNewUser(userRepository);
        questionsOfType("묘사");
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis("I like it.", "g", "d", null, "i", 60));
        when(geminiService.summarize(anyString(), anyBoolean())).thenReturn(new GeminiDto.OverallFeedback("IM1", "좋아요"));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    // ========== 이상한 Gemini 응답 ========== //

    @Test
    void 문제_유형이_컬럼보다_길어도_시험을_시작한다() {
        questionsOfType("아주 긴 유형 ".repeat(20));

        ExamDto.StartResponse started = examService.startExam(false, null);

        assertThat(started.getQuestions()).hasSize(10).allSatisfy(q -> assertThat(q.getType()).hasSizeLessThanOrEqualTo(50));
    }

    @Test
    void 예상_등급에_설명이_붙어_와도_시험을_끝낸다() {
        when(geminiService.summarize(anyString(), anyBoolean()))
                .thenReturn(new GeminiDto.OverallFeedback("IM2 (Intermediate Mid 2)", "좋아요"));
        ExamDto.StartResponse started = examService.startExam(false, null);
        submitFirst(started);

        assertThat(examService.completeExam(started.getExamId()).getEstimatedLevel()).isEqualTo("IM2");
    }

    @Test
    void 점수가_범위를_벗어나면_0에서_100_사이로_맞춘다() {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis("I like it.", "g", "d", null, "i", 850));
        ExamDto.StartResponse started = examService.startExam(false, null);
        submitFirst(started);

        assertThat(examService.completeExam(started.getExamId()).getAnswers().getFirst().getScore()).isEqualTo(100);
    }

    // ========== 이상한 요청 ========== //

    @Test
    void 주제_목록에_null이_섞여도_나머지_주제로_시작한다() {
        ExamDto.StartResponse started = examService.startExam(false, Arrays.asList(null, ExamTopic.MOVIES));

        assertThat(started.getTopic()).isEqualTo("영화 보기");
        assertThat(examService.startExam(false, Arrays.asList((ExamTopic) null)).getTopic()).isNull();
    }

    @Test
    void 형식이_잘못된_오디오_타입은_받지_않는다() {
        ExamDto.StartResponse started = examService.startExam(false, null);
        Long questionId = started.getQuestions().getFirst().getQuestionId();

        for (String type : List.of("audio/", "audio/a b", "audio/" + "x".repeat(200))) {
            assertThatThrownBy(() -> examService.submitAnswer(started.getExamId(), questionId,
                    new MockMultipartFile("audio", "a.wav", type, new byte[]{1})))
                    .isInstanceOf(BadRequestException.class);
        }
    }

    @Test
    void 재발급_요청의_Access_Token이_빈_문자열이면_토큰_오류() {
        String refreshToken = tokenProvider.generateRefreshToken();
        authService.updateRefreshToken(user.getId(), refreshToken);

        assertThatThrownBy(() -> authService.reissue(new AuthDto.ReissueRequest("", refreshToken)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void 프로필_사진_주소가_너무_길어도_가입된다() {
        User saved = userRepository.save(User.UserSaveBuilder().email("a@example.com").nickname("a")
                .imageUrl("https://example.com/" + "x".repeat(600)).socialType(SocialType.GOOGLE)
                .socialId("long-image-" + user.getId()).role(Role.ROLE_USER).build());

        assertThat(saved.getImageUrl()).isNull();
    }

    // ========== 상황 ========== //

    @Test
    void 나중에_없앤_주제로_본_회차가_있어도_마이페이지가_열린다() {
        ExamDto.StartResponse started = examService.startExam(false, List.of(ExamTopic.MOVIES));
        submitFirst(started);
        examService.completeExam(started.getExamId());
        jdbcTemplate.update("update exam set topics = 'REMOVED_TOPIC,MOVIES' where exam_id = ?", started.getExamId());

        assertThat(historyService.getHistory()).singleElement()
                .satisfies(h -> assertThat(h.getTopic()).isEqualTo("영화 보기"));

        jdbcTemplate.update("update exam set topics = 'REMOVED_TOPIC' where exam_id = ?", started.getExamId());
        assertThat(historyService.getHistory().getFirst().getTopic()).isNull();
    }

    @Test
    void 분석_대기열이_가득_차도_업로드는_성공하고_끝낼_때_다시_분석한다() {
        TaskRejectedException full = new TaskRejectedException("queue full");
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) analysisExecutor;
        doThrow(full).when(executor).execute(any());
        doThrow(full).when(executor).submit(any(Runnable.class));
        doThrow(full).when(executor).submit(any(Callable.class));
        ExamDto.StartResponse started = examService.startExam(false, null);

        AnswerDto.UploadResponse uploaded = submitFirst(started);

        assertThat(examService.getAnswerFeedback(uploaded.getAnswerId()).getStatus()).isEqualTo(AnswerStatus.FAILED);
        assertThat(examService.completeExam(started.getExamId()).getAnswers().getFirst().getStatus()).isEqualTo(AnswerStatus.DONE);
    }

    @Test
    void 서버가_꺼져_분석이_중단된_답변은_다시_켜면_실패로_바뀌고_끝낼_때_다시_분석한다() {
        ExamDto.StartResponse started = examService.startExam(false, null);
        AnswerDto.UploadResponse uploaded = submitFirst(started);
        examService.completeExam(started.getExamId()); // 백그라운드 분석이 끝나기를 기다림
        jdbcTemplate.update("update exam set status = 'IN_PROGRESS', round_number = null where exam_id = ?", started.getExamId());
        jdbcTemplate.update("update answer set status = 'ANALYZING' where answer_id = ?", uploaded.getAnswerId());

        answerAnalysisService.failInterruptedAnalyses(); // 서버가 켜질 때 InterruptedAnalysisCleaner가 부른다

        assertThat(examService.getAnswerFeedback(uploaded.getAnswerId()).getStatus()).isEqualTo(AnswerStatus.FAILED);
        assertThat(examService.completeExam(started.getExamId()).getAnswers().getFirst().getStatus()).isEqualTo(AnswerStatus.DONE);
    }

    @Test
    void 같은_문제를_동시에_두_번_올려도_둘_다_성공하고_답변은_하나다() throws Exception {
        int count = 6;
        ExamDto.StartResponse started = examService.startExam(false, null);
        CountDownLatch ready = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Future<AnswerDto.UploadResponse>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(() -> {
                    TestLogin.loginAs(user);
                    try {
                        ready.await();
                        return submitFirst(started);
                    } finally {
                        TestLogin.logout();
                    }
                }));
            }
            ready.countDown();
            for (Future<AnswerDto.UploadResponse> f : futures) {
                assertThat(f.get(30, TimeUnit.SECONDS).getAnswerId()).isNotNull();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(answerRepository.findAllByExamId(started.getExamId())).hasSize(1);
        assertThat(examService.completeExam(started.getExamId()).getAnswers().getFirst().getStatus()).isEqualTo(AnswerStatus.DONE);
    }

    private void questionsOfType(String type) {
        when(geminiService.generateQuestions(eq(10), anyBoolean(), any())).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeminiDto.GeneratedQuestion(type, "Question " + i))
                .toList());
    }

    private AnswerDto.UploadResponse submitFirst(ExamDto.StartResponse started) {
        return examService.submitAnswer(started.getExamId(), started.getQuestions().getFirst().getQuestionId(),
                new MockMultipartFile("audio", "answer.wav", "audio/wav", new byte[]{1, 2, 3, 4}));
    }
}
