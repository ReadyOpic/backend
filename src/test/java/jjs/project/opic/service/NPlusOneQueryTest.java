package jjs.project.opic.service;

import jakarta.persistence.EntityManagerFactory;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.dto.AnswerAnalysis;
import jjs.project.opic.dto.AnswerUploadResponse;
import jjs.project.opic.dto.ExamStartResponse;
import jjs.project.opic.dto.GeneratedQuestion;
import jjs.project.opic.dto.OverallFeedback;
import jjs.project.opic.dto.QuestionDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.UnfinishedExamResponse;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.support.TestLogin;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

// N+1 확인용: 조회 한 번에 SQL이 몇 번 나가는지 Hibernate 통계로 센다.
// 문제/답변/회차 수가 늘어도 SQL 수가 그대로여야 N+1이 없는 것이다.
@SpringBootTest(properties = "exam.analysis-poll-interval-ms=50")
class NPlusOneQueryTest {

    @Autowired ExamService examService;
    @Autowired HistoryService historyService;
    @Autowired UserRepository userRepository;
    @Autowired AnswerRepository answerRepository;
    @Autowired EntityManagerFactory entityManagerFactory;
    @MockitoBean GeminiService geminiService;

    private Statistics statistics;

    @BeforeEach
    void setUp() {
        TestLogin.loginAsNewUser(userRepository);
        when(geminiService.generateQuestions(10, false, null)).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeneratedQuestion("묘사", "Question " + i))
                .toList());
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new AnswerAnalysis("I like music.", "문법 좋음", "톤 안정적", null, "I really love music.", 70));
        when(geminiService.summarize(anyString(), eq(false))).thenReturn(new OverallFeedback("IM2", "좋습니다."));
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void 회차_피드백_조회는_답변_수와_상관없이_SQL_2번() throws InterruptedException {
        ExamStartResponse started = startAndAnswerAll();
        examService.completeExam(started.getSessionId());

        SessionFeedbackResponse feedback = countQueries("회차 피드백", () -> examService.getFeedback(started.getSessionId()));
        long feedbackQueries = lastCount;
        countQueries("회차 상세", () -> historyService.getSessionDetail(started.getSessionId()));
        long detailQueries = lastCount;

        assertThat(feedback.getAnswers()).hasSize(10);
        assertThat(feedback.getAnswers()).extracting("orderNo").containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        assertThat(feedbackQueries).isEqualTo(2);  // 회차+문제 1번, 답변+문제 1번
        assertThat(detailQueries).isEqualTo(2);
    }

    @Test
    void 답변_하나_피드백_조회는_SQL_1번() throws InterruptedException {
        ExamStartResponse started = examService.startExam(false, null);
        AnswerUploadResponse uploaded = examService.submitAnswer(started.getSessionId(),
                started.getQuestions().getFirst().getQuestionId(), wav());
        waitForAnalyses(started.getSessionId());

        var dto = countQueries("답변 피드백", () -> examService.getAnswerFeedback(uploaded.getAnswerId()));

        assertThat(dto.getQuestion()).isEqualTo("Question 1");
        assertThat(lastCount).isEqualTo(1);  // 답변+문제를 한 번에
    }

    @Test
    void 이어하기_조회는_SQL_3번() throws InterruptedException {
        ExamStartResponse started = startAndAnswerAll();

        UnfinishedExamResponse unfinished = countQueries("이어하기", examService::getUnfinishedExam);

        assertThat(unfinished.getQuestions()).hasSize(10);
        assertThat(lastCount).isEqualTo(3);  // 회차(limit 1), 문제, 답변+문제
    }

    @Test
    void 새로하기_삭제는_회차_수가_늘어도_조회_SQL이_늘지_않는다() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            ExamStartResponse s = examService.startExam(false, null);
            examService.submitAnswer(s.getSessionId(), s.getQuestions().getFirst().getQuestionId(), wav());
            waitForAnalyses(s.getSessionId());
        }

        countQueries("새로하기(회차 3개)", () -> {
            examService.deleteUnfinishedExams();
            return null;
        });

        // 조회 2번(회차+문제, 답변+문제) + 삭제(답변 3 + 문제 30 + 회차 3)
        assertThat(statistics.getPrepareStatementCount() - statistics.getEntityDeleteCount()).isEqualTo(2);
        assertThat(examService.getUnfinishedExam()).isNull();
    }

    @Test
    void 마이페이지_목록은_회차_수와_상관없이_SQL_1번() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            ExamStartResponse s = examService.startExam(false, null);
            examService.submitAnswer(s.getSessionId(), s.getQuestions().getFirst().getQuestionId(), wav());
            examService.completeExam(s.getSessionId());
        }

        var history = countQueries("마이페이지 목록", historyService::getHistory);

        assertThat(history).hasSize(3);
        assertThat(lastCount).isEqualTo(1);
    }

    // ========== 유틸성 메소드 ========== //

    private long lastCount;

    private <T> T countQueries(String label, Supplier<T> action) {
        statistics.clear();
        T result = action.get();
        lastCount = statistics.getPrepareStatementCount();
        System.out.printf("[N+1 check] %s: SQL %d번 (삭제 %d건 포함)%n", label, lastCount, statistics.getEntityDeleteCount());
        return result;
    }

    private ExamStartResponse startAndAnswerAll() throws InterruptedException {
        ExamStartResponse started = examService.startExam(false, null);
        for (QuestionDto q : started.getQuestions()) {
            examService.submitAnswer(started.getSessionId(), q.getQuestionId(), wav());
        }
        waitForAnalyses(started.getSessionId());
        return started;
    }

    // 백그라운드 분석이 끝날 때까지 기다림
    private void waitForAnalyses(Long sessionId) throws InterruptedException {
        EnumSet<AnswerStatus> pending = EnumSet.of(AnswerStatus.UPLOADED, AnswerStatus.ANALYZING);
        for (int i = 0; i < 100; i++) {
            if (answerRepository.countByQuestionSessionIdAndStatusIn(sessionId, pending) == 0) {
                return;
            }
            Thread.sleep(50);
        }
    }

    private static MockMultipartFile wav() {
        return new MockMultipartFile("audio", "answer.wav", "audio/wav", new byte[]{1, 2, 3, 4});
    }
}
