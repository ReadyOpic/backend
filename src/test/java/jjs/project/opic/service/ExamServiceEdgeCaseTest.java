package jjs.project.opic.service;

import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.dto.AnswerAnalysis;
import jjs.project.opic.dto.ExamStartResponse;
import jjs.project.opic.dto.GeneratedQuestion;
import jjs.project.opic.dto.OverallFeedback;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.GeminiException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.exception.UnauthorizedException;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.support.TestLogin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** ExamFlowTest가 다루지 않는 예외 상황과 초보자 모드 세부 동작. Gemini는 mock이다. */
@SpringBootTest(properties = "exam.analysis-poll-interval-ms=50")
class ExamServiceEdgeCaseTest {

    static final String SAMPLE = "I like it / and I go there.";

    @Autowired ExamService examService;
    @Autowired HistoryService historyService;
    @Autowired UserRepository userRepository;
    @MockitoBean GeminiService geminiService;

    @BeforeEach
    void setUp() {
        TestLogin.loginAsNewUser(userRepository); // 테스트마다 새 회원으로 로그인
        // Gemini가 일반 모드에도 예시 답안을 실수로 넣어 보내는 상황까지 같이 본다.
        when(geminiService.generateQuestions(eq(10), anyBoolean(), any())).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeneratedQuestion("묘사", "Question " + i, SAMPLE))
                .toList());
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new AnswerAnalysis("I like it.", "g", "d", null, "i", 60));
        when(geminiService.summarize(anyString(), anyBoolean())).thenReturn(new OverallFeedback("IM1", "좋아요"));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void 일반_모드는_Gemini가_예시_답안을_보내도_저장하지_않는다() {
        ExamStartResponse started = examService.startExam(false, null);

        assertThat(started.getQuestions()).allSatisfy(q -> assertThat(q.getSampleAnswer()).isNull());
        assertThat(examService.getFeedback(started.getSessionId()).getAnswers())
                .allSatisfy(a -> assertThat(a.getSampleAnswer()).isNull());
    }

    @Test
    void 문제_생성이_실패하면_회차를_만들지_않는다() {
        when(geminiService.generateQuestions(10, false, null)).thenThrow(new GeminiException("Gemini 호출 실패", null));
        int before = historyService.getHistory().size();

        assertThatThrownBy(() -> examService.startExam(false, null)).isInstanceOf(GeminiException.class);
        assertThat(historyService.getHistory()).hasSize(before);
    }

    @Test
    void 없는_회차에_업로드하면_NotFound() {
        assertThatThrownBy(() -> examService.submitAnswer(999_999L, 1L, wav()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void 다른_회차의_문제_id로_업로드하면_NotFound() {
        ExamStartResponse a = examService.startExam(false, null);
        ExamStartResponse b = examService.startExam(false, null);

        assertThatThrownBy(() -> examService.submitAnswer(a.getSessionId(),
                b.getQuestions().getFirst().getQuestionId(), wav()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void 빈_녹음은_BadRequest() {
        ExamStartResponse started = examService.startExam(false, null);
        MockMultipartFile empty = new MockMultipartFile("audio", "a.wav", "audio/wav", new byte[0]);

        assertThatThrownBy(() -> examService.submitAnswer(started.getSessionId(),
                started.getQuestions().getFirst().getQuestionId(), empty))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void codecs가_붙은_webm도_받고_타입은_정리해서_저장한다() {
        ExamStartResponse started = examService.startExam(false, null);
        MockMultipartFile webm = new MockMultipartFile("audio", "a.webm", "Audio/WebM; codecs=opus", new byte[]{1, 2});

        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), webm);
        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());

        Long answerId = feedback.getAnswers().getFirst().getAnswerId();
        assertThat(historyService.getAudio(answerId).getContentType()).isEqualTo("audio/webm");
        verify(geminiService).analyzeAnswer(anyString(), any(), any(), eq("audio/webm"));
    }

    @Test
    void 답변_없이_끝내면_BadRequest이고_회차는_끝나지_않는다() {
        ExamStartResponse started = examService.startExam(false, null);

        assertThatThrownBy(() -> examService.completeExam(started.getSessionId()))
                .isInstanceOf(BadRequestException.class);
        assertThat(examService.getFeedback(started.getSessionId()).getRoundNo()).isNull();
        verify(geminiService, never()).summarize(anyString(), anyBoolean());
    }

    @Test
    void 없는_회차를_끝내면_NotFound() {
        assertThatThrownBy(() -> examService.completeExam(999_999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void 두_번_끝내도_종합_피드백은_한_번만_만들고_회차_번호도_같다() {
        ExamStartResponse started = examService.startExam(false, null);
        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());

        SessionFeedbackResponse first = examService.completeExam(started.getSessionId());
        SessionFeedbackResponse second = examService.completeExam(started.getSessionId());

        assertThat(second.getRoundNo()).isEqualTo(first.getRoundNo());
        assertThat(second.getCompletedAt()).isEqualTo(first.getCompletedAt());
        verify(geminiService, times(1)).summarize(anyString(), eq(false));
    }

    @Test
    void 끝낸_회차마다_회차_번호가_1씩_늘어난다() {
        SessionFeedbackResponse a = finishOne(false);
        SessionFeedbackResponse b = finishOne(false);

        assertThat(b.getRoundNo()).isEqualTo(a.getRoundNo() + 1);
        assertThat(historyService.getHistory().getFirst().getRoundNo()).isEqualTo(b.getRoundNo()); // 최신이 위
    }

    @Test
    void 여러_회차를_동시에_끝내도_회차_번호가_겹치지_않는다() throws Exception {
        User user = TestLogin.loginAsNewUser(userRepository);
        int count = 5;
        List<Long> sessionIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ExamStartResponse started = examService.startExam(false, null);
            examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());
            sessionIds.add(started.getSessionId());
        }

        // 같은 순간에 출발하도록 latch로 묶고, 스레드마다 같은 사용자로 로그인한다 (SecurityContext는 스레드별)
        CountDownLatch ready = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Future<SessionFeedbackResponse>> futures = sessionIds.stream()
                    .map(id -> pool.submit(() -> {
                        TestLogin.loginAs(user);
                        try {
                            ready.await();
                            return examService.completeExam(id);
                        } finally {
                            TestLogin.logout();
                        }
                    }))
                    .toList();
            ready.countDown();

            List<Integer> roundNos = new ArrayList<>();
            for (Future<SessionFeedbackResponse> f : futures) {
                roundNos.add(f.get(30, TimeUnit.SECONDS).getRoundNo());
            }
            assertThat(roundNos).containsExactlyInAnyOrder(1, 2, 3, 4, 5);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void 재시도도_실패한_답변이_있어도_나머지로_피드백을_만든다() {
        ExamStartResponse started = examService.startExam(false, null);
        Long q1 = started.getQuestions().get(0).getQuestionId();
        Long q2 = started.getQuestions().get(1).getQuestionId();
        when(geminiService.analyzeAnswer(eq("Question 2"), any(), any(), anyString()))
                .thenThrow(new GeminiException("Gemini 호출 실패 (500)", null));

        examService.submitAnswer(started.getSessionId(), q1, wav());
        examService.submitAnswer(started.getSessionId(), q2, wav());
        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());

        assertThat(feedback.getAnswers().get(0).getStatus()).isEqualTo(AnswerStatus.DONE);
        assertThat(feedback.getAnswers().get(1).getStatus()).isEqualTo(AnswerStatus.FAILED);
        assertThat(feedback.getRoundNo()).isNotNull();

        ArgumentCaptor<String> report = ArgumentCaptor.forClass(String.class);
        verify(geminiService).summarize(report.capture(), eq(false));
        assertThat(report.getValue()).contains("### Q2", "(analysis failed)", "### Q3", "(no answer)");
    }

    @Test
    void 초보자_종합_피드백_요청에는_예시_답안과_끊어_읽기_피드백이_들어간다() {
        when(geminiService.analyzeAnswer(anyString(), eq(SAMPLE), any(), anyString()))
                .thenReturn(new AnswerAnalysis("I like it and I go there.", null, "발음 좋음", "it 뒤에서 쉬세요", null, 80));
        when(geminiService.summarize(anyString(), eq(true))).thenReturn(new OverallFeedback(null, "연습해요"));

        ExamStartResponse started = examService.startExam(true, null);
        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());
        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());

        ArgumentCaptor<String> report = ArgumentCaptor.forClass(String.class);
        verify(geminiService).summarize(report.capture(), eq(true));
        assertThat(report.getValue())
                .contains("Model answer: " + SAMPLE, "Pause / phrasing feedback: it 뒤에서 쉬세요")
                .doesNotContain("Grammar feedback");
        assertThat(feedback.getEstimatedLevel()).isNull();
        assertThat(historyService.getHistory().getFirst().isBeginnerMode()).isTrue();
    }

    @Test
    void 회차_번호는_사용자마다_1부터_센다() {
        finishOne(false);
        finishOne(false);

        TestLogin.loginAsNewUser(userRepository);
        assertThat(historyService.getHistory()).isEmpty();
        assertThat(finishOne(false).getRoundNo()).isEqualTo(1);
    }

    @Test
    void 다른_사람의_회차와_녹음은_보이지_않는다() {
        SessionFeedbackResponse mine = finishOne(false);
        Long answerId = mine.getAnswers().getFirst().getAnswerId();

        TestLogin.loginAsNewUser(userRepository);

        assertThat(historyService.getHistory()).isEmpty();
        assertThatThrownBy(() -> historyService.getSessionDetail(mine.getSessionId())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> historyService.getAudio(answerId)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> examService.getFeedback(mine.getSessionId())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> examService.completeExam(mine.getSessionId())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void 다른_사람의_진행_중_회차에는_녹음을_올릴_수_없다() {
        ExamStartResponse started = examService.startExam(false, null);

        TestLogin.loginAsNewUser(userRepository);

        assertThatThrownBy(() -> examService.submitAnswer(started.getSessionId(),
                started.getQuestions().getFirst().getQuestionId(), wav()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void 로그인하지_않으면_Gemini를_부르지_않고_Unauthorized() {
        TestLogin.logout();

        assertThatThrownBy(() -> examService.startExam(false, null)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> historyService.getHistory()).isInstanceOf(UnauthorizedException.class);
        verify(geminiService, never()).generateQuestions(anyInt(), anyBoolean(), any());
    }

    private SessionFeedbackResponse finishOne(boolean beginnerMode) {
        ExamStartResponse started = examService.startExam(beginnerMode, null);
        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());
        return examService.completeExam(started.getSessionId());
    }

    private static MockMultipartFile wav() {
        return new MockMultipartFile("audio", "answer.wav", "audio/wav", new byte[]{1, 2, 3, 4});
    }
}
