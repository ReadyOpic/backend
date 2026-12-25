package jjs.project.opic.service;

import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.QuestionDto;

import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.*;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.ExamRepository;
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
    @Autowired ExamRepository examRepository;
    @Autowired AnswerRepository answerRepository;
    @Autowired AudioStorageService audioStorageService;
    @MockitoBean GeminiService geminiService;

    @BeforeEach
    void setUp() {
        TestLogin.loginAsNewUser(userRepository); // 테스트마다 새 회원으로 로그인
        when(geminiService.generateQuestions(10, false, null)).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeminiDto.GeneratedQuestion("묘사", "Question " + i))
                .toList());
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis("I like music.", "문법 좋음", "톤 안정적", null, "I really love music.", 70));
        when(geminiService.summarize(anyString(), eq(false))).thenReturn(new GeminiDto.OverallFeedback("IM2", "전체적으로 좋습니다."));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void fullExamFlow() {
        ExamDto.StartResponse started = examService.startExam(false, null);
        assertThat(started.getQuestions()).hasSize(10);
        assertThat(started.getQuestions().getFirst().getOrderNumber()).isEqualTo(1);

        for (QuestionDto.Response q : started.getQuestions()) {
            examService.submitAnswer(started.getExamId(), q.getQuestionId(), wav());
        }
        // 같은 문제 다시 녹음 -> 덮어쓰기
        QuestionDto.Response first = started.getQuestions().getFirst();
        examService.submitAnswer(started.getExamId(), first.getQuestionId(), wav());

        ExamDto.FeedbackResponse feedback = examService.completeExam(started.getExamId());

        assertThat(feedback.getEstimatedLevel()).isEqualTo("IM2");
        assertThat(feedback.getOverallFeedback()).isEqualTo("전체적으로 좋습니다.");
        assertThat(feedback.getRoundNumber()).isNotNull();
        assertThat(feedback.getAnswers()).hasSize(10)
                .allSatisfy(a -> {
                    assertThat(a.getStatus()).isEqualTo(AnswerStatus.DONE);
                    assertThat(a.getTranscript()).isEqualTo("I like music.");
                });

        List<ExamDto.SummaryResponse> history = historyService.getHistory();
        assertThat(history).extracting(ExamDto.SummaryResponse::getExamId).contains(started.getExamId());

        ExamDto.FeedbackResponse detail = historyService.getExamDetail(started.getExamId());
        AnswerDto.AudioFile audio = historyService.getAudio(detail.getAnswers().getFirst().getAnswerId());
        assertThat(audio.getContentType()).isEqualTo("audio/wav");
        assertThat(audio.getResource().exists()).isTrue();

        // 완료된 회차에는 더 이상 녹음을 올릴 수 없다
        assertThatThrownBy(() -> examService.submitAnswer(started.getExamId(), first.getQuestionId(), wav()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void highlightsAreStoredAndShownInFeedbackAndHistory() {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis("Yesterday I go there.", "g", "d", null, "i",
                        List.of(new GeminiDto.AnswerIssue("go", "Yesterday I go there.", "TENSE", "went", "과거형이에요.")), 60));

        ExamDto.StartResponse started = examService.startExam(false, null);
        examService.submitAnswer(started.getExamId(), started.getQuestions().getFirst().getQuestionId(), wav());
        ExamDto.FeedbackResponse feedback = examService.completeExam(started.getExamId());
        ExamDto.FeedbackResponse detail = historyService.getExamDetail(started.getExamId());

        assertThat(List.of(feedback, detail)).allSatisfy(f -> {
            assertThat(f.getAnswers().getFirst().getHighlights()).singleElement().satisfies(h -> {
                assertThat(h.getType()).isEqualTo(HighlightType.TENSE);
                assertThat(h.getStart()).isEqualTo(12);
                assertThat(h.getEnd()).isEqualTo(14);
                assertThat(h.getCorrection()).isEqualTo("went");
                assertThat(h.getExplanation()).isEqualTo("과거형이에요.");
            });
            assertThat(f.getAnswers().get(1).getHighlights()).isEmpty(); // 답하지 않은 문제
        });
    }

    @Test
    void beginnerModeFlow() {
        when(geminiService.generateQuestions(10, true, null)).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeminiDto.GeneratedQuestion("묘사", "Question " + i, "I like it / and I go there."))
                .toList());
        when(geminiService.analyzeAnswer(anyString(), eq("I like it / and I go there."), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis("I like it and I go there.", null, "발음 좋음",
                        "'it and'는 it 뒤에서 쉬세요", null, 80));
        when(geminiService.summarize(anyString(), eq(true))).thenReturn(new GeminiDto.OverallFeedback(null, "끊어 읽기를 연습해요."));

        ExamDto.StartResponse started = examService.startExam(true, null);
        assertThat(started.isBeginnerMode()).isTrue();
        assertThat(started.getQuestions()).hasSize(10)
                .allSatisfy(q -> assertThat(q.getSampleAnswer()).isEqualTo("I like it / and I go there."));

        examService.submitAnswer(started.getExamId(), started.getQuestions().getFirst().getQuestionId(), wav());
        ExamDto.FeedbackResponse feedback = examService.completeExam(started.getExamId());

        assertThat(feedback.isBeginnerMode()).isTrue();
        assertThat(feedback.getEstimatedLevel()).isNull();
        assertThat(feedback.getOverallFeedback()).isEqualTo("끊어 읽기를 연습해요.");
        AnswerDto.FeedbackResponse first = feedback.getAnswers().getFirst();
        assertThat(first.getSampleAnswer()).isEqualTo("I like it / and I go there.");
        assertThat(first.getPauseFeedback()).isEqualTo("'it and'는 it 뒤에서 쉬세요");
        assertThat(first.getGrammarFeedback()).isNull();
        // 답하지 않은 문제에도 예시 답안은 보인다
        assertThat(feedback.getAnswers().get(1).getSampleAnswer()).isNotNull();
    }

    @Test
    void topicModeKeepsTopicOnExamAndHistory() {
        when(geminiService.generateQuestions(10, false, List.of(ExamTopic.OVERSEAS_TRAVEL, ExamTopic.SHOPPING))).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeminiDto.GeneratedQuestion("묘사", "Travel question " + i, null))
                .toList());
        when(geminiService.summarize(anyString(), eq(false))).thenReturn(new GeminiDto.OverallFeedback("IM2", "좋아요"));

        ExamDto.StartResponse started = examService.startExam(false, List.of(ExamTopic.OVERSEAS_TRAVEL, ExamTopic.SHOPPING));
        assertThat(started.getTopic()).isEqualTo("해외여행, 쇼핑하기");
        assertThat(started.getQuestions().getFirst().getContent()).isEqualTo("Travel question 1");
        assertThat(examService.getUnfinishedExam().getTopic()).isEqualTo("해외여행, 쇼핑하기");

        examService.submitAnswer(started.getExamId(), started.getQuestions().getFirst().getQuestionId(), wav());
        ExamDto.FeedbackResponse feedback = examService.completeExam(started.getExamId());
        assertThat(feedback.getTopic()).isEqualTo("해외여행, 쇼핑하기");
        assertThat(historyService.getHistory())
                .filteredOn(h -> h.getExamId().equals(started.getExamId()))
                .singleElement()
                .satisfies(h -> assertThat(h.getTopic()).isEqualTo("해외여행, 쇼핑하기"));
        assertThat(examService.getTopics()).extracting(ExamDto.TopicResponse::getLabel).contains("독서", "해외여행", "집에서 보내는 휴가");
    }

    @Test
    void normalModeHasNoSampleAnswer() {
        ExamDto.StartResponse started = examService.startExam(false, null);
        assertThat(started.isBeginnerMode()).isFalse();
        assertThat(started.getQuestions().getFirst().getSampleAnswer()).isNull();
    }

    @Test
    void failedAnalysisIsRetriedOnComplete() {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenThrow(new RuntimeException("boom"))
                .thenReturn(new GeminiDto.AnswerAnalysis("retry ok", "g", "d", null, "i", 50));

        ExamDto.StartResponse started = examService.startExam(false, null);
        examService.submitAnswer(started.getExamId(), started.getQuestions().getFirst().getQuestionId(), wav());

        ExamDto.FeedbackResponse feedback = examService.completeExam(started.getExamId());

        assertThat(feedback.getAnswers().getFirst().getTranscript()).isEqualTo("retry ok");
        assertThat(feedback.getAnswers().get(1).getAnswerId()).isNull(); // 답하지 않은 문제
    }

    @Test
    void answerFeedbackCanBeReadRightAfterUpload() throws InterruptedException {
        ExamDto.StartResponse started = examService.startExam(false, null);
        QuestionDto.Response first = started.getQuestions().getFirst();
        AnswerDto.UploadResponse uploaded = examService.submitAnswer(started.getExamId(), first.getQuestionId(), wav());

        // 화면처럼 분석이 끝날 때까지 반복 조회
        AnswerDto.FeedbackResponse feedback = examService.getAnswerFeedback(uploaded.getAnswerId());
        for (int i = 0; i < 100 && feedback.getStatus().isPending(); i++) {
            Thread.sleep(50);
            feedback = examService.getAnswerFeedback(uploaded.getAnswerId());
        }

        assertThat(feedback.getStatus()).isEqualTo(AnswerStatus.DONE);
        assertThat(feedback.getQuestionId()).isEqualTo(first.getQuestionId());
        assertThat(feedback.getOrderNumber()).isEqualTo(1);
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
        ExamDto.StartResponse started = examService.startExam(false, null);
        MockMultipartFile text = new MockMultipartFile("audio", "a.txt", "text/plain", new byte[]{1});
        assertThatThrownBy(() -> examService.submitAnswer(started.getExamId(),
                started.getQuestions().getFirst().getQuestionId(), text))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void unfinishedExamCanBeResumedFromNextQuestion() throws InterruptedException {
        assertThat(examService.getUnfinishedExam()).isNull();

        ExamDto.StartResponse started = examService.startExam(false, null);
        List<QuestionDto.Response> qs = started.getQuestions();
        examService.submitAnswer(started.getExamId(), qs.get(0).getQuestionId(), wav());
        examService.submitAnswer(started.getExamId(), qs.get(2).getQuestionId(), wav()); // 2번은 건너뜀
        waitForAnalyses(started.getExamId());

        ExamDto.UnfinishedResponse unfinished = examService.getUnfinishedExam();
        assertThat(unfinished.getExamId()).isEqualTo(started.getExamId());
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
        ExamDto.StartResponse done = examService.startExam(false, null);
        examService.submitAnswer(done.getExamId(), done.getQuestions().getFirst().getQuestionId(), wav());
        assertThat(examService.completeExam(done.getExamId()).getRoundNumber()).isEqualTo(1);

        // 다음 회차는 1번만 녹음하고 나옴
        ExamDto.StartResponse left = examService.startExam(false, null);
        AnswerDto.UploadResponse uploaded = examService.submitAnswer(left.getExamId(),
                left.getQuestions().getFirst().getQuestionId(), wav());
        waitForAnalyses(left.getExamId());
        String audioKey = answerRepository.findById(uploaded.getAnswerId()).orElseThrow().getAudioKey();
        assertThat(audioStorageService.load(audioKey).exists()).isTrue();

        // 다른 사용자가 새로 하기를 눌러도 내 회차는 그대로
        User me = userRepository.findById(SecurityUtil.getCurrentMemberId()).orElseThrow();
        TestLogin.loginAsNewUser(userRepository);
        examService.deleteUnfinishedExams();
        assertThat(examRepository.findById(left.getExamId())).isPresent();
        TestLogin.loginAs(me);

        examService.deleteUnfinishedExams();

        assertThat(examRepository.findById(left.getExamId())).isEmpty();
        assertThat(answerRepository.findById(uploaded.getAnswerId())).isEmpty();
        assertThatThrownBy(() -> audioStorageService.load(audioKey)).isInstanceOf(NotFoundException.class);
        assertThat(examService.getUnfinishedExam()).isNull();
        // 끝낸 회차는 남아 있고, 다음에 끝내는 회차는 2회차가 된다
        assertThat(examRepository.findById(done.getExamId())).isPresent();
        ExamDto.StartResponse next = examService.startExam(false, null);
        examService.submitAnswer(next.getExamId(), next.getQuestions().getFirst().getQuestionId(), wav());
        assertThat(examService.completeExam(next.getExamId()).getRoundNumber()).isEqualTo(2);
    }

    // 백그라운드 분석이 끝날 때까지 기다림 (지우는 도중에 분석이 저장하지 않게)
    private void waitForAnalyses(Long examId) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            boolean pending = answerRepository.findAllByExamId(examId).stream()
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
