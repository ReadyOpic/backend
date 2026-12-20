package jjs.project.opic.service;

import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.*;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.ExamSessionRepository;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.support.TestLogin;
import jjs.project.opic.util.SecurityUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "exam.analysis-poll-interval-ms=50")
class ExamFlowTest {

    @Autowired ExamService examService;
    @Autowired HistoryService historyService;
    @Autowired UserRepository userRepository;
    @Autowired ExamSessionRepository sessionRepository;
    @Autowired AnswerRepository answerRepository;
    @Autowired AudioStorageService audioStorageService;
    @MockitoBean GeminiService geminiService;

    @BeforeEach
    void setUp() {
        TestLogin.loginAsNewUser(userRepository); // 테스트마다 새 회원으로 로그인
        when(geminiService.generateQuestions(10, false, null)).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeneratedQuestion("묘사", "Question " + i))
                .toList());
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new AnswerAnalysis("I like music.", "문법 좋음", "톤 안정적", null, "I really love music.", 70));
        when(geminiService.summarize(anyString(), eq(false))).thenReturn(new OverallFeedback("IM2", "전체적으로 좋습니다."));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void fullExamFlow() {
        ExamStartResponse started = examService.startExam(false, null);
        assertThat(started.getQuestions()).hasSize(10);
        assertThat(started.getQuestions().getFirst().getOrderNo()).isEqualTo(1);

        for (QuestionDto q : started.getQuestions()) {
            examService.submitAnswer(started.getSessionId(), q.getQuestionId(), wav());
        }
        // 같은 문제 다시 녹음 -> 덮어쓰기
        QuestionDto first = started.getQuestions().getFirst();
        examService.submitAnswer(started.getSessionId(), first.getQuestionId(), wav());

        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());

        assertThat(feedback.getEstimatedLevel()).isEqualTo("IM2");
        assertThat(feedback.getOverallFeedback()).isEqualTo("전체적으로 좋습니다.");
        assertThat(feedback.getRoundNo()).isNotNull();
        assertThat(feedback.getAnswers()).hasSize(10)
                .allSatisfy(a -> {
                    assertThat(a.getStatus()).isEqualTo(AnswerStatus.DONE);
                    assertThat(a.getTranscript()).isEqualTo("I like music.");
                });

        List<SessionSummaryDto> history = historyService.getHistory();
        assertThat(history).extracting(SessionSummaryDto::getSessionId).contains(started.getSessionId());

        SessionFeedbackResponse detail = historyService.getSessionDetail(started.getSessionId());
        AudioFileDto audio = historyService.getAudio(detail.getAnswers().getFirst().getAnswerId());
        assertThat(audio.getContentType()).isEqualTo("audio/wav");
        assertThat(audio.getResource().exists()).isTrue();

        // 완료된 회차에는 더 이상 녹음을 올릴 수 없다
        assertThatThrownBy(() -> examService.submitAnswer(started.getSessionId(), first.getQuestionId(), wav()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void beginnerModeFlow() {
        when(geminiService.generateQuestions(10, true, null)).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeneratedQuestion("묘사", "Question " + i, "I like it / and I go there."))
                .toList());
        when(geminiService.analyzeAnswer(anyString(), eq("I like it / and I go there."), any(), anyString()))
                .thenReturn(new AnswerAnalysis("I like it and I go there.", null, "발음 좋음",
                        "'it and'는 it 뒤에서 쉬세요", null, 80));
        when(geminiService.summarize(anyString(), eq(true))).thenReturn(new OverallFeedback(null, "끊어 읽기를 연습해요."));

        ExamStartResponse started = examService.startExam(true, null);
        assertThat(started.isBeginnerMode()).isTrue();
        assertThat(started.getQuestions()).hasSize(10)
                .allSatisfy(q -> assertThat(q.getSampleAnswer()).isEqualTo("I like it / and I go there."));

        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());
        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());

        assertThat(feedback.isBeginnerMode()).isTrue();
        assertThat(feedback.getEstimatedLevel()).isNull();
        assertThat(feedback.getOverallFeedback()).isEqualTo("끊어 읽기를 연습해요.");
        AnswerFeedbackDto first = feedback.getAnswers().getFirst();
        assertThat(first.getSampleAnswer()).isEqualTo("I like it / and I go there.");
        assertThat(first.getPauseFeedback()).isEqualTo("'it and'는 it 뒤에서 쉬세요");
        assertThat(first.getGrammarFeedback()).isNull();
        // 답하지 않은 문제에도 예시 답안은 보인다
        assertThat(feedback.getAnswers().get(1).getSampleAnswer()).isNotNull();
    }

    @Test
    void topicModeKeepsTopicOnSessionAndHistory() {
        when(geminiService.generateQuestions(10, false, List.of(ExamTopic.OVERSEAS_TRAVEL, ExamTopic.SHOPPING))).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeneratedQuestion("묘사", "Travel question " + i, null))
                .toList());
        when(geminiService.summarize(anyString(), eq(false))).thenReturn(new OverallFeedback("IM2", "좋아요"));

        ExamStartResponse started = examService.startExam(false, List.of(ExamTopic.OVERSEAS_TRAVEL, ExamTopic.SHOPPING));
        assertThat(started.getTopic()).isEqualTo("해외여행, 쇼핑하기");
        assertThat(started.getQuestions().getFirst().getContent()).isEqualTo("Travel question 1");
        assertThat(examService.getUnfinishedExam().getTopic()).isEqualTo("해외여행, 쇼핑하기");

        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());
        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());
        assertThat(feedback.getTopic()).isEqualTo("해외여행, 쇼핑하기");
        assertThat(historyService.getHistory())
                .filteredOn(h -> h.getSessionId().equals(started.getSessionId()))
                .singleElement()
                .satisfies(h -> assertThat(h.getTopic()).isEqualTo("해외여행, 쇼핑하기"));
        assertThat(examService.getTopics()).extracting(TopicDto::getLabel).contains("독서", "해외여행", "집에서 보내는 휴가");
    }

    @Test
    void normalModeHasNoSampleAnswer() {
        ExamStartResponse started = examService.startExam(false, null);
        assertThat(started.isBeginnerMode()).isFalse();
        assertThat(started.getQuestions().getFirst().getSampleAnswer()).isNull();
    }

    @Test
    void failedAnalysisIsRetriedOnComplete() {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenThrow(new RuntimeException("boom"))
                .thenReturn(new AnswerAnalysis("retry ok", "g", "d", null, "i", 50));

        ExamStartResponse started = examService.startExam(false, null);
        examService.submitAnswer(started.getSessionId(), started.getQuestions().getFirst().getQuestionId(), wav());

        SessionFeedbackResponse feedback = examService.completeExam(started.getSessionId());

        assertThat(feedback.getAnswers().getFirst().getTranscript()).isEqualTo("retry ok");
        assertThat(feedback.getAnswers().get(1).getAnswerId()).isNull(); // 답하지 않은 문제
    }

    @Test
    void answerFeedbackCanBeReadRightAfterUpload() throws InterruptedException {
        ExamStartResponse started = examService.startExam(false, null);
        QuestionDto first = started.getQuestions().getFirst();
        AnswerUploadResponse uploaded = examService.submitAnswer(started.getSessionId(), first.getQuestionId(), wav());

        // 화면처럼 분석이 끝날 때까지 반복 조회
        AnswerFeedbackDto feedback = examService.getAnswerFeedback(uploaded.getAnswerId());
        for (int i = 0; i < 100 && feedback.getStatus().isPending(); i++) {
            Thread.sleep(50);
            feedback = examService.getAnswerFeedback(uploaded.getAnswerId());
        }

        assertThat(feedback.getStatus()).isEqualTo(AnswerStatus.DONE);
        assertThat(feedback.getQuestionId()).isEqualTo(first.getQuestionId());
        assertThat(feedback.getOrderNo()).isEqualTo(1);
        assertThat(feedback.getQuestion()).isEqualTo("Question 1");
        assertThat(feedback.getTranscript()).isEqualTo("I like music.");
        assertThat(feedback.getScore()).isEqualTo(70);
        // 조회는 DB만 읽으므로 분석(Gemini 호출)은 업로드 때의 1번뿐
        verify(geminiService, times(1)).analyzeAnswer(anyString(), any(), any(), anyString());

        // 다른 사용자는 남의 답변 피드백을 볼 수 없다
        TestLogin.loginAsNewUser(userRepository);
        assertThatThrownBy(() -> examService.getAnswerFeedback(uploaded.getAnswerId()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void rejectsNonAudioUpload() {
        ExamStartResponse started = examService.startExam(false, null);
        MockMultipartFile text = new MockMultipartFile("audio", "a.txt", "text/plain", new byte[]{1});
        assertThatThrownBy(() -> examService.submitAnswer(started.getSessionId(),
                started.getQuestions().getFirst().getQuestionId(), text))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void unfinishedExamCanBeResumedFromNextQuestion() throws InterruptedException {
        assertThat(examService.getUnfinishedExam()).isNull();

        ExamStartResponse started = examService.startExam(false, null);
        List<QuestionDto> qs = started.getQuestions();
        examService.submitAnswer(started.getSessionId(), qs.get(0).getQuestionId(), wav());
        examService.submitAnswer(started.getSessionId(), qs.get(2).getQuestionId(), wav()); // 2번은 건너뜀
        waitForAnalyses(started.getSessionId());

        UnfinishedExamResponse unfinished = examService.getUnfinishedExam();
        assertThat(unfinished.getSessionId()).isEqualTo(started.getSessionId());
        assertThat(unfinished.isBeginnerMode()).isFalse();
        assertThat(unfinished.getQuestions()).hasSize(10);
        assertThat(unfinished.getAnsweredCount()).isEqualTo(2);
        assertThat(unfinished.getStartIndex()).isEqualTo(3); // 마지막으로 녹음한 3번 다음, 4번 문제부터

        // 끝내지 않은 회차는 번호가 없고 마이페이지에도 안 보인다
        assertThat(historyService.getHistory()).isEmpty();

        // 다른 사용자에게는 보이지 않는다
        TestLogin.loginAsNewUser(userRepository);
        assertThat(examService.getUnfinishedExam()).isNull();
    }

    @Test
    void deleteUnfinishedExamsRemovesQuestionsAnswersAndAudio() throws InterruptedException {
        // 1회차는 끝까지 마친다
        ExamStartResponse done = examService.startExam(false, null);
        examService.submitAnswer(done.getSessionId(), done.getQuestions().getFirst().getQuestionId(), wav());
        assertThat(examService.completeExam(done.getSessionId()).getRoundNo()).isEqualTo(1);

        // 다음 회차는 1번만 녹음하고 나옴
        ExamStartResponse left = examService.startExam(false, null);
        AnswerUploadResponse uploaded = examService.submitAnswer(left.getSessionId(),
                left.getQuestions().getFirst().getQuestionId(), wav());
        waitForAnalyses(left.getSessionId());
        String audioKey = answerRepository.findById(uploaded.getAnswerId()).orElseThrow().getAudioKey();
        assertThat(audioStorageService.load(audioKey).exists()).isTrue();

        // 다른 사용자가 새로 하기를 눌러도 내 회차는 그대로
        User me = userRepository.findById(SecurityUtil.getCurrentMemberId()).orElseThrow();
        TestLogin.loginAsNewUser(userRepository);
        examService.deleteUnfinishedExams();
        assertThat(sessionRepository.findById(left.getSessionId())).isPresent();
        TestLogin.loginAs(me);

        examService.deleteUnfinishedExams();

        assertThat(sessionRepository.findById(left.getSessionId())).isEmpty();
        assertThat(answerRepository.findById(uploaded.getAnswerId())).isEmpty();
        assertThatThrownBy(() -> audioStorageService.load(audioKey)).isInstanceOf(NotFoundException.class);
        assertThat(examService.getUnfinishedExam()).isNull();
        // 끝낸 회차는 남아 있고, 다음에 끝내는 회차는 2회차가 된다
        assertThat(sessionRepository.findById(done.getSessionId())).isPresent();
        ExamStartResponse next = examService.startExam(false, null);
        examService.submitAnswer(next.getSessionId(), next.getQuestions().getFirst().getQuestionId(), wav());
        assertThat(examService.completeExam(next.getSessionId()).getRoundNo()).isEqualTo(2);
    }

    // 백그라운드 분석이 끝날 때까지 기다림 (지우는 도중에 분석이 저장하지 않게)
    private void waitForAnalyses(Long sessionId) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            boolean pending = answerRepository.findAllBySessionId(sessionId).stream()
                    .anyMatch(a -> a.getStatus().isPending());
            if (!pending) {
                return;
            }
            Thread.sleep(50);
        }
    }

    private static MockMultipartFile wav() {
        return new MockMultipartFile("audio", "answer.wav", "audio/wav", new byte[]{1, 2, 3, 4});
    }
}
