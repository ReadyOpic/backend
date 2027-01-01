package jjs.project.opic.service;

import jakarta.persistence.EntityManagerFactory;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.SentenceDto;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.GeminiException;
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
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

// 하루 5문장 연습에서 생길 수 있는 예상 버그
@SpringBootTest(properties = "storage.local.path=./build/test-uploads-sentence-edge")
class SentenceEdgeCaseTest {

    private static final Path SENTENCE_FILES = Path.of("./build/test-uploads-sentence-edge/sentences");
    private static final MockMultipartFile AUDIO = new MockMultipartFile("audio", "a.wav", "audio/wav", new byte[]{1, 2, 3});

    @Autowired SentenceService sentenceService;
    @Autowired UserRepository userRepository;
    @Autowired EntityManagerFactory entityManagerFactory;
    @MockitoBean GeminiService geminiService;
    @MockitoSpyBean AudioStorageService audioStorageService;

    @BeforeEach
    void setUp() throws IOException {
        FileSystemUtils.deleteRecursively(SENTENCE_FILES); // 지난 실행에서 남은 파일이 섞이지 않게
        TestLogin.loginAsNewUser(userRepository);
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    // ========== 전치사 설명 ========== //

    // since와 for를 비교하는 것은 맞는 설명이다
    @Test
    void 목록에_없는_전치사를_다른_전치사와_비교해_설명해도_보여_준다() {
        assertThat(prepositionsOf("I have lived here since last year.",
                explained("since last year", "시작한 때는 since, 기간은 for로 말해요."))).containsExactly("since last year");
    }

    // "walk around"는 around로 끝나도 중간에 잘린 구절이 아니다
    @Test
    void 부사로_끝나는_구동사_구절도_보여_준다() {
        assertThat(prepositionsOf("I go to the park to walk around.",
                explained("to walk around", "왜 가는지 목적을 말할 때는 to 뒤에 동사를 써요."))).containsExactly("to walk around");
    }

    @Test
    void 소유격으로_끝나_잘린_구절은_보여_주지_않는다() {
        assertThat(prepositionsOf("I watch movies with our kids.",
                explained("with our", "함께하는 사람은 with로 말해요."))).isEmpty();
    }

    @Test
    void 글자가_없는_전치사_구절은_조용히_뺀다() {
        assertThat(prepositionsOf("I watch movies at home.",
                explained("~", "설명"), explained("...", "설명"), explained("at home", null))).containsExactly("at home");
    }

    // ========== 다른 어순 ========== //

    @Test
    void 따옴표_모양만_다른_어순도_정답으로_인정한다() {
        List<String> alternatives = startWith(new GeminiDto.GeneratedSentence("영화가 좋으면 또 봐.", "If it's good, I watch it again.",
                List.of("I watch it again if it’s good."), null, null)).getAlternatives();

        assertThat(alternatives).hasSize(1);
    }

    @Test
    void 비었거나_단어_수가_다른_어순은_뺀다() {
        List<String> alternatives = startWith(new GeminiDto.GeneratedSentence("나는 나는 법을 알아.", "I know that that works.",
                Arrays.asList(null, "", "That works I know.", "That I know that works."), null, null)).getAlternatives();

        assertThat(alternatives).containsExactly("That I know that works.");
    }

    // ========== 단어별 피드백 ========== //

    @Test
    void 단어_결과에_null이_섞이면_서버_오류가_아니라_Gemini_오류로_알린다() {
        Long sentenceId = startWith(sentence("I watch movies.")).getSentenceId();
        when(geminiService.analyzeSentence(anyList(), any(), any())).thenReturn(new GeminiDto.SentenceAnalysis("I watch",
                Arrays.asList(new GeminiDto.WordAnalysis(1, "GOOD", "I", ""), null), ""));

        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, "I watch movies.", AUDIO))
                .isInstanceOf(GeminiException.class);
    }

    @Test
    void 말없이_녹음해도_모두_빠뜨림으로_저장되고_상세에서_보인다() {
        Long sentenceId = startWith(sentence("I watch movies.")).getSentenceId();
        when(geminiService.analyzeSentence(anyList(), any(), any())).thenReturn(new GeminiDto.SentenceAnalysis(null,
                IntStream.rangeClosed(1, 3).mapToObj(i -> new GeminiDto.WordAnalysis(i, "MISSING", null, null)).toList(), null));
        sentenceService.analyzeRecording(sentenceId, "I watch movies.", AUDIO);

        Long practiceId = sentenceService.getPractices().getFirst().getPracticeId();
        assertThat(sentenceService.getPracticeDetail(practiceId).getSentences().getFirst().getFeedback().getWords()).hasSize(3);
    }

    // 탭 두 개에서 같은 문장의 피드백을 동시에 받는 경우
    @Test
    void 같은_문장을_동시에_두_번_올려도_녹음_파일은_하나만_남는다() throws Exception {
        goodFor(3);
        SecurityContext login = SecurityContextHolder.getContext();
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 10; round++) {
                Long sentenceId = startWith(sentence("I watch movies.")).getSentenceId();
                CyclicBarrier stored = new CyclicBarrier(2); // 두 요청이 녹음을 저장한 뒤 함께 DB로 간다
                doAnswer(call -> {
                    Object key = call.callRealMethod();
                    stored.await(5, TimeUnit.SECONDS);
                    return key;
                }).when(audioStorageService).store(any(), anyString());

                List<Future<?>> uploads = Stream.generate(() -> executor.submit(() -> {
                    SecurityContextHolder.setContext(login);
                    sentenceService.analyzeRecording(sentenceId, "I watch movies.", AUDIO);
                })).limit(2).<Future<?>>map(f -> f).toList();
                for (Future<?> upload : uploads) {
                    upload.get(10, TimeUnit.SECONDS);
                }

                try (Stream<Path> files = Files.list(SENTENCE_FILES.resolve(String.valueOf(sentenceId)))) {
                    assertThat(files.count()).as("%d번째 시도에서 남은 녹음 파일", round + 1).isEqualTo(1);
                }
            }
        }
    }

    // ========== 시작, 기록 ========== //

    @Test
    void 주제를_전부_고르거나_null이_섞여도_시작한다() {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList())).thenReturn(List.of(sentence("I watch movies.")));

        assertThat(sentenceService.startPractice(false, Arrays.asList(ExamTopic.values()))).hasSize(1);
        assertThat(sentenceService.startPractice(false, Collections.singletonList(null))).hasSize(1);
    }

    @Test
    void id가_없는_요청은_404이고_문장이_비면_400() {
        assertThatThrownBy(() -> sentenceService.getAudio(null)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> sentenceService.getPracticeDetail(null)).isInstanceOf(NotFoundException.class);
        Long sentenceId = startWith(sentence("I watch movies.")).getSentenceId();
        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, "", AUDIO)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void 기록_목록과_상세는_연습_수와_상관없이_SQL_1번() {
        goodFor(3);
        for (int i = 0; i < 3; i++) {
            sentenceService.analyzeRecording(startWith(sentence("I watch movies.")).getSentenceId(), "I watch movies.", AUDIO);
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        statistics.clear();
        List<SentenceDto.PracticeSummaryResponse> practices = sentenceService.getPractices();
        assertThat(practices).hasSize(3);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);

        statistics.clear();
        sentenceService.getPracticeDetail(practices.getFirst().getPracticeId());
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    // ========== 유틸성 메소드 ========== //

    private static GeminiDto.GeneratedSentence sentence(String english) {
        return new GeminiDto.GeneratedSentence("예문", english, null, null, null);
    }

    private static GeminiDto.GeneratedExpression explained(String phrase, String explanation) {
        return new GeminiDto.GeneratedExpression(phrase, "뜻", explanation);
    }

    private SentenceDto.Response startWith(GeminiDto.GeneratedSentence generated) {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList())).thenReturn(List.of(generated));
        return sentenceService.startPractice(false, null).getFirst();
    }

    private List<String> prepositionsOf(String english, GeminiDto.GeneratedExpression... prepositions) {
        return startWith(new GeminiDto.GeneratedSentence("예문", english, null, null, List.of(prepositions)))
                .getPrepositions().stream().map(SentenceDto.ExpressionResponse::getExpression).toList();
    }

    private void goodFor(int count) {
        when(geminiService.analyzeSentence(anyList(), any(), any())).thenReturn(new GeminiDto.SentenceAnalysis("ok",
                IntStream.rangeClosed(1, count).mapToObj(i -> new GeminiDto.WordAnalysis(i, "GOOD", "", "")).toList(), "좋아요."));
    }
}
