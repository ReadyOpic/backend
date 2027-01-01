package jjs.project.opic.service;

import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.MistakeNote;
import jjs.project.opic.domain.Question;
import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.MistakeNoteDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.MistakeNoteRepository;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.support.TestLogin;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.StringWriter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

// 오답노트와 주제 표시에서 생길 수 있는 예상 버그. 테이블을 바꿔 보는 테스트가 있어 DB를 따로 쓴다.
@SpringBootTest(properties = {"exam.analysis-poll-interval-ms=50",
        "spring.datasource.url=jdbc:h2:mem:opic-mistake-edge;MODE=MySQL;DB_CLOSE_DELAY=-1"})
class MistakeNoteEdgeCaseTest {

    private static final String GO_SENTENCE = "Yesterday I go there.";

    @Autowired ExamService examService;
    @Autowired MistakeNoteService mistakeNoteService;
    @Autowired MistakeNoteRepository mistakeNoteRepository;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired TransactionTemplate tx;
    @MockitoBean GeminiService geminiService;

    private User me;

    @BeforeEach
    void setUp() {
        me = TestLogin.loginAsNewUser(userRepository);
        when(geminiService.generateQuestions(eq(10), anyBoolean(), any())).thenReturn(IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new GeminiDto.GeneratedQuestion("묘사", "Question " + i)).toList());
        when(geminiService.summarize(anyString(), anyBoolean())).thenReturn(new GeminiDto.OverallFeedback("IM2", "좋습니다."));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    // 허용하는 값 목록(ENUM, CHECK)이 테이블에 박히면 ddl-auto=update가 나중에 늘어난 유형을 추가하지 않는다
    @Test
    void 유형_컬럼에_허용_값_목록이_박히지_않는다() {
        assertThat(mysqlCreateTable("mistake_note")).contains("type varchar(20)").doesNotContain("'TENSE'");
    }

    // PLURAL이 생기기 전에 만들어진 테이블처럼 DB가 오답노트 저장을 거절하는 경우
    @Test
    void 오답노트를_저장하지_못해도_시험은_끝낼_수_있다() {
        jdbcTemplate.update("delete from mistake_note"); // 다른 테스트가 남긴 PLURAL이 있으면 제약을 걸 수 없다
        jdbcTemplate.execute("alter table mistake_note add constraint old_type check (type <> 'PLURAL')");
        try {
            takeExam("I have two friend.", new GeminiDto.AnswerIssue("friend", null, "PLURAL", "friends", "복수형"));
        } finally {
            jdbcTemplate.execute("alter table mistake_note drop constraint old_type");
        }

        assertThat(examService.getUnfinishedExam()).isNull(); // 끝난 시험으로 남는다
        assertThat(mistakeNoteService.getMistakeNotes(null)).isEmpty();
    }

    // 카드를 뒤집자마자 "외웠어요"를 누르면 두 요청이 겹친다
    @Test
    void 복습_기록과_외웠어요가_겹쳐도_외운_표시가_남는다() {
        takeExam(GO_SENTENCE, go());
        Long id = onlyNote().getMistakeNoteId();
        TransactionTemplate other = new TransactionTemplate(tx.getTransactionManager());
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        tx.executeWithoutResult(status -> {
            MistakeNote reading = mistakeNoteRepository.findById(id).orElseThrow();  // 복습 요청이 먼저 읽고
            other.executeWithoutResult(s -> mistakeNoteService.memorizeMistakeNote(id)); // 그 사이 외웠어요가 저장됨
            reading.review();
        });

        assertThat(mistakeNoteService.getMistakeNotes(null)).isEmpty();
    }

    // 받아쓰기의 따옴표 모양은 Gemini가 매번 다르게 줄 수 있다
    @Test
    void 따옴표_모양만_다르면_같은_표현이다() {
        takeExam("He don't like it.", new GeminiDto.AnswerIssue("don't", null, "PLURAL", "doesn't", "수일치"));
        takeExam("He don’t like it.", new GeminiDto.AnswerIssue("don’t", null, "PLURAL", "doesn’t", "수일치"));

        assertThat(mistakeNoteService.getMistakeNotes(null)).singleElement()
                .satisfies(note -> assertThat(note.getMistakeCount()).isEqualTo(2));
    }

    // Gemini는 같은 표현을 마침표까지 묶어서 줄 때도 있다
    @Test
    void 끝의_문장부호만_다르면_같은_표현이다() {
        takeExam("I have two friend.", new GeminiDto.AnswerIssue("friend", null, "PLURAL", "friends", "복수형"));
        takeExam("I have two friend.", new GeminiDto.AnswerIssue("friend.", null, "PLURAL", "friends.", "복수형"));

        assertThat(mistakeNoteService.getMistakeNotes(null)).singleElement()
                .satisfies(note -> assertThat(note.getMistakeCount()).isEqualTo(2));
    }

    @Test
    void 문장부호가_없는_원문과_맨_끝_표현도_저장된다() {
        takeExam("yesterday i go", new GeminiDto.AnswerIssue("go", null, "TENSE", "went", null));

        assertThat(onlyNote().getSentence()).isEqualTo("yesterday i go");
        assertThat(onlyNote().getExplanation()).isNull();
    }

    @Test
    void 여러_문장에_걸친_표현은_문장을_모두_담는다() {
        takeExam("Hello. I go. There yesterday. Bye.",
                new GeminiDto.AnswerIssue("go. There", null, "AWKWARD", "went there", "한 문장으로"));

        assertThat(onlyNote().getSentence()).isEqualTo("I go. There yesterday.");
    }

    @Test
    void 아주_긴_표현도_저장된다() {
        String sentence = "I go there " + "very ".repeat(300) + "often.";
        takeExam(sentence, new GeminiDto.AnswerIssue(sentence, null, "AWKWARD", "I often go there.", "짧게"));

        assertThat(onlyNote().getOriginal()).isEqualTo(sentence);
    }

    @Test
    void 초보자_모드처럼_하이라이트가_없으면_오답노트가_비어_있다() {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis("I go.", null, "d", "p", null, 60));
        finishExam();

        assertThat(mistakeNoteService.getMistakeNotes(null)).isEmpty();
    }

    @Test
    void id가_없는_요청은_404() {
        assertThatThrownBy(() -> mistakeNoteService.reviewMistakeNote(null)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> mistakeNoteService.memorizeMistakeNote(null)).isInstanceOf(NotFoundException.class);
    }

    // ========== 주제 칩 ========== //

    // 화면의 주제 칩은 서버가 준 이름을 ", "로 나눈다
    @Test
    void 주제를_전부_골라도_저장되고_이름에_쉼표가_없다() {
        ExamDto.StartResponse started = examService.startExam(false, Arrays.asList(ExamTopic.values()));

        assertThat(started.getTopic().split(", ")).hasSize(ExamTopic.values().length);
        assertThat(examService.getUnfinishedExam().getTopic()).isEqualTo(started.getTopic());
    }

    // ========== 유틸성 메소드 ========== //

    private static GeminiDto.AnswerIssue go() {
        return new GeminiDto.AnswerIssue("go", GO_SENTENCE, "TENSE", "went", "과거형");
    }

    private MistakeNoteDto.Response onlyNote() {
        List<MistakeNoteDto.Response> notes = mistakeNoteService.getMistakeNotes(null);
        assertThat(notes).hasSize(1);
        return notes.getFirst();
    }

    private void takeExam(String transcript, GeminiDto.AnswerIssue... issues) {
        when(geminiService.analyzeAnswer(anyString(), any(), any(), anyString()))
                .thenReturn(new GeminiDto.AnswerAnalysis(transcript, "g", "d", null, "i", List.of(issues), 60));
        finishExam();
    }

    private void finishExam() {
        ExamDto.StartResponse started = examService.startExam(false, null);
        examService.submitAnswer(started.getExamId(), started.getQuestions().getFirst().getQuestionId(),
                new MockMultipartFile("audio", "answer.wav", "audio/wav", new byte[]{1, 2, 3, 4}));
        examService.completeExam(started.getExamId());
    }

    // DB에 연결하지 않고, Hibernate가 MySQL에 보낼 CREATE TABLE 문만 확인한다
    private static String mysqlCreateTable(String tableName) {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false").build();
        try {
            StringWriter ddl = new StringWriter();
            Metadata metadata = new MetadataSources(registry)
                    .addAnnotatedClasses(MistakeNote.class, Exam.class, User.class, Question.class).buildMetadata();
            SchemaManagementToolCoordinator.process(metadata, registry, Map.of(
                    "jakarta.persistence.schema-generation.scripts.action", "create",
                    "jakarta.persistence.schema-generation.scripts.create-target", ddl), null);
            return ddl.toString().lines().filter(line -> line.contains("create table " + tableName + " "))
                    .findFirst().orElseThrow(() -> new AssertionError(ddl));
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
