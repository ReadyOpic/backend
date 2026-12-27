package jjs.project.opic.service;

import jakarta.persistence.EntityManagerFactory;
import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.MistakeNoteDto;
import jjs.project.opic.exception.NotFoundException;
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

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

// 시험을 끝내면 틀린 표현이 오답노트에 쌓이고, 외우면 빠지고, 또 틀리면 돌아오는 흐름
@SpringBootTest(properties = "exam.analysis-poll-interval-ms=50")
class MistakeNoteFlowTest {

    private static final GeminiDto.AnswerIssue GO = new GeminiDto.AnswerIssue("go", "Yesterday I go there.", "TENSE", "went", "과거형이에요.");
    private static final GeminiDto.AnswerIssue FUN = new GeminiDto.AnswerIssue("very fun", "It was very fun.", "AWKWARD", "a lot of fun", "더 자연스러워요.");
    private static final String TRANSCRIPT = "I like music. Yesterday I go there. It was very fun.";

    @Autowired ExamService examService;
    @Autowired MistakeNoteService mistakeNoteService;
    @Autowired UserRepository userRepository;
    @Autowired EntityManagerFactory entityManagerFactory;
    @MockitoBean GeminiService geminiService;

    private User me;

    @BeforeEach
    void setUp() {
        me = TestLogin.loginAsNewUser(userRepository);
        when(geminiService.generateQuestions(10, false, null)).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeminiDto.GeneratedQuestion("묘사", "Question " + i))
                .toList());
        when(geminiService.summarize(anyString(), eq(false))).thenReturn(new GeminiDto.OverallFeedback("IM2", "좋습니다."));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void 끝낸_시험의_표현이_문장과_문제와_함께_저장된다() {
        takeExam(1, TRANSCRIPT, GO, FUN);

        assertThat(mistakeNoteService.getMistakeNotes(null)).hasSize(2);
        assertThat(mistakeNoteService.getMistakeNotes(HighlightType.TENSE)).singleElement().satisfies(note -> {
            assertThat(note.getOriginal()).isEqualTo("go");
            assertThat(note.getCorrection()).isEqualTo("went");
            assertThat(note.getExplanation()).isEqualTo("과거형이에요.");
            assertThat(note.getSentence()).isEqualTo("Yesterday I go there.");
            assertThat(note.getQuestion()).isEqualTo("Question 1");
            assertThat(note.getMistakeCount()).isEqualTo(1);
            assertThat(note.getReviewCount()).isZero();
        });
        assertThat(mistakeNoteService.getMistakeNotes(HighlightType.AWKWARD)).singleElement()
                .satisfies(note -> assertThat(note.getSentence()).isEqualTo("It was very fun."));
    }

    @Test
    void 같은_표현은_횟수만_늘고_자주_틀린_순으로_나온다() {
        takeExam(2, TRANSCRIPT, GO);                     // 한 시험에서 2번
        takeExam(1, "GO there. It was very fun.", FUN,  // 다음 시험에서 1번 (대소문자가 달라도 같은 표현)
                new GeminiDto.AnswerIssue("GO", "GO there.", "TENSE", "Went", "과거형!"));

        List<MistakeNoteDto.Response> notes = mistakeNoteService.getMistakeNotes(null);
        assertThat(notes).extracting(MistakeNoteDto.Response::getOriginal).containsExactly("go", "very fun");
        assertThat(notes).extracting(MistakeNoteDto.Response::getMistakeCount).containsExactly(3, 1);
        assertThat(notes.getFirst().getSentence()).isEqualTo("GO there."); // 가장 최근 문장
    }

    @Test
    void 고친_표현이_다르면_다른_실수로_본다() {
        takeExam(1, TRANSCRIPT, GO);
        takeExam(1, "She go home.", new GeminiDto.AnswerIssue("go", "She go home.", "PLURAL", "goes", "주어가 She라서 goes예요."));

        assertThat(mistakeNoteService.getMistakeNotes(null)).extracting(MistakeNoteDto.Response::getCorrection)
                .containsExactlyInAnyOrder("went", "goes");
    }

    @Test
    void 단복수_오류는_단복수_유형으로만_조회된다() {
        takeExam(1, "I have two friend. Yesterday I go there.", GO,
                new GeminiDto.AnswerIssue("friend", "I have two friend.", "PLURAL", "friends", "두 명이라 복수형이에요."));

        assertThat(mistakeNoteService.getMistakeNotes(HighlightType.PLURAL)).singleElement()
                .satisfies(note -> assertThat(note.getOriginal()).isEqualTo("friend"));
        assertThat(mistakeNoteService.getMistakeNotes(HighlightType.TENSE)).singleElement()
                .satisfies(note -> assertThat(note.getOriginal()).isEqualTo("go"));
    }

    // 단복수 유형이 생기기 전에 시제로 저장된 표현
    @Test
    void 시제로_저장됐던_단복수_오류를_또_틀리면_같은_카드의_유형이_바뀐다() {
        takeExam(1, "I have two friend.", new GeminiDto.AnswerIssue("friend", null, "TENSE", "friends", "복수형이에요."));
        takeExam(1, "I have two friend.", new GeminiDto.AnswerIssue("friend", null, "PLURAL", "friends", "복수형이에요."));

        assertThat(mistakeNoteService.getMistakeNotes(null)).singleElement().satisfies(note -> {
            assertThat(note.getType()).isEqualTo(HighlightType.PLURAL);
            assertThat(note.getMistakeCount()).isEqualTo(2);
        });
    }

    @Test
    void 고친_표현이_없는_하이라이트는_저장하지_않는다() {
        takeExam(1, TRANSCRIPT, new GeminiDto.AnswerIssue("go", "Yesterday I go there.", "TENSE", null, "틀렸어요."));
        assertThat(mistakeNoteService.getMistakeNotes(null)).isEmpty();
    }

    @Test
    void 외우면_빠지고_다음_시험에서_또_틀리면_돌아온다() {
        takeExam(1, TRANSCRIPT, GO);
        Long id = mistakeNoteService.getMistakeNotes(null).getFirst().getMistakeNoteId();

        mistakeNoteService.reviewMistakeNote(id);
        assertThat(mistakeNoteService.getMistakeNotes(null).getFirst().getReviewCount()).isEqualTo(1);
        mistakeNoteService.memorizeMistakeNote(id);
        assertThat(mistakeNoteService.getMistakeNotes(null)).isEmpty();

        takeExam(1, TRANSCRIPT, GO);
        assertThat(mistakeNoteService.getMistakeNotes(null)).singleElement().satisfies(note -> {
            assertThat(note.getMistakeNoteId()).isEqualTo(id);
            assertThat(note.getMistakeCount()).isEqualTo(2);
            assertThat(note.getReviewCount()).isEqualTo(1);
        });
    }

    @Test
    void 끝낸_회차를_다시_끝내도_횟수가_늘지_않는다() {
        Long examId = takeExam(1, TRANSCRIPT, GO);
        examService.completeExam(examId);
        assertThat(mistakeNoteService.getMistakeNotes(null).getFirst().getMistakeCount()).isEqualTo(1);
    }

    @Test
    void 남의_오답노트는_보이지도_바뀌지도_않는다() {
        takeExam(1, TRANSCRIPT, GO);
        Long id = mistakeNoteService.getMistakeNotes(null).getFirst().getMistakeNoteId();

        TestLogin.loginAsNewUser(userRepository);
        assertThat(mistakeNoteService.getMistakeNotes(null)).isEmpty();
        assertThatThrownBy(() -> mistakeNoteService.memorizeMistakeNote(id)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> mistakeNoteService.reviewMistakeNote(id)).isInstanceOf(NotFoundException.class);

        TestLogin.loginAs(me);
        assertThat(mistakeNoteService.getMistakeNotes(null)).hasSize(1);
    }

    @Test
    void 목록_조회는_표현_수와_상관없이_SQL_1번() {
        takeExam(1, TRANSCRIPT, GO, FUN);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        assertThat(mistakeNoteService.getMistakeNotes(null)).hasSize(2);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    // ========== 유틸성 메소드 ========== //

    // 앞에서부터 answerCount개 문제에 같은 답변을 하고 시험을 끝낸다
    private Long takeExam(int answerCount, String transcript, GeminiDto.AnswerIssue... issues) {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis(transcript, "g", "d", null, "i", List.of(issues), 60));
        ExamDto.StartResponse started = examService.startExam(false, null);
        started.getQuestions().stream().limit(answerCount).forEach(q -> examService.submitAnswer(started.getExamId(),
                q.getQuestionId(), new MockMultipartFile("audio", "answer.wav", "audio/wav", new byte[]{1, 2, 3, 4})));
        examService.completeExam(started.getExamId());
        return started.getExamId();
    }
}
