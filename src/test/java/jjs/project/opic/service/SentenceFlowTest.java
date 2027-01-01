package jjs.project.opic.service;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.WordStatus;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.SentenceDto;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.GeminiException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.support.TestLogin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// 하루 5문장 연습: 예문 만들기 -> 녹음 -> 단어별 피드백
@SpringBootTest
class SentenceFlowTest {

    private static final List<ExamTopic> MOVIES = List.of(ExamTopic.MOVIES);
    private static final MockMultipartFile AUDIO = new MockMultipartFile("audio", "a.wav", "audio/wav", new byte[]{1, 2, 3});

    private static final String ENGLISH = "I watch movies.";

    @Autowired SentenceService sentenceService;
    @Autowired UserRepository userRepository;
    @MockitoBean GeminiService geminiService;

    @BeforeEach
    void setUp() {
        TestLogin.loginAsNewUser(userRepository);
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList()))
                .thenReturn(Collections.nCopies(5, new GeminiDto.GeneratedSentence(" 나는 영화를 봐. ", "I  watch - movies. ", List.of(),
                        List.of(new GeminiDto.GeneratedExpression("watch movies", "영화를 보다", "취미를 말할 때 써요."),
                                new GeminiDto.GeneratedExpression("watch", " ", "뜻이 비어 있음")),
                        List.of(new GeminiDto.GeneratedExpression("watch movies", "보러", "목적을 말할 때 써요.")))));
    }

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void 예문_5개가_조각으로_나누기_좋게_정리되어_나온다() {
        List<SentenceDto.Response> sentences = sentenceService.startPractice(false, MOVIES);

        assertThat(sentences).hasSize(5).allSatisfy(sentence -> {
            assertThat(sentence.getSentenceId()).isNotNull();
            assertThat(sentence.getKorean()).isEqualTo("나는 영화를 봐.");
            assertThat(sentence.getEnglish()).isEqualTo("I watch movies.");
            assertThat(sentence.getExpressions()).extracting(SentenceDto.ExpressionResponse::getMeaning).containsExactly("영화를 보다");
            assertThat(sentence.getPrepositions()).extracting(SentenceDto.ExpressionResponse::getMeaning).containsExactly("보러");
        });
        verify(geminiService).generateSentences(5, false, MOVIES, List.of());
    }

    @Test
    void 다음_연습에는_내가_이미_푼_예문을_알려_준다() {
        sentenceService.startPractice(true, null);
        sentenceService.startPractice(true, null);
        verify(geminiService).generateSentences(5, true, null, Collections.nCopies(5, "I watch movies."));

        TestLogin.loginAsNewUser(userRepository); // 다른 사용자에게는 섞이지 않는다
        sentenceService.startPractice(false, null);
        verify(geminiService).generateSentences(5, false, null, List.of());
    }

    @Test
    void 글자가_없는_영어_문장이면_저장하지_않고_실패한다() {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList()))
                .thenReturn(List.of(new GeminiDto.GeneratedSentence("안녕", "...", null, null, null)));
        assertThatThrownBy(() -> sentenceService.startPractice(false, null)).isInstanceOf(GeminiException.class);
    }

    @Test
    void 단어별_피드백은_순서가_섞여_와도_정답_단어에_맞춘다() {
        analysisReturns(new GeminiDto.WordAnalysis(3, "MISSING", "", "빼먹었어요."),
                new GeminiDto.WordAnalysis(1, "GOOD", "I", ""),
                new GeminiDto.WordAnalysis(2, "WRONG", "wash", "watch예요."));

        SentenceDto.FeedbackResponse feedback = sentenceService.analyzeRecording(newSentenceId(), ENGLISH, AUDIO);

        assertThat(feedback.getWords()).extracting(SentenceDto.WordResponse::getWord).containsExactly("I", "watch", "movies.");
        assertThat(feedback.getWords()).extracting(SentenceDto.WordResponse::getStatus)
                .containsExactly(WordStatus.GOOD, WordStatus.WRONG, WordStatus.MISSING);
        assertThat(feedback.getWords().get(1).getHeard()).isEqualTo("wash");
        assertThat(feedback.getTranscript()).isEqualTo("I wash");
        verify(geminiService).analyzeSentence(eq(List.of("I", "watch", "movies.")), any(), eq("audio/wav"));
    }

    @Test
    void 빠진_단어나_모르는_상태가_있으면_잘_말한_것으로_치지_않고_실패한다() {
        Long sentenceId = newSentenceId();

        analysisReturns(new GeminiDto.WordAnalysis(1, "GOOD", "I", ""), new GeminiDto.WordAnalysis(2, "GOOD", "watch", ""));
        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO)).isInstanceOf(GeminiException.class);

        analysisReturns(new GeminiDto.WordAnalysis(1, "GOOD", "I", ""), new GeminiDto.WordAnalysis(2, "GOOD", "watch", ""),
                new GeminiDto.WordAnalysis(3, "PERFECT", "movies", ""));
        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO)).isInstanceOf(GeminiException.class);
    }

    @Test
    void 피드백을_받은_연습만_녹음과_함께_기록에_남는다() throws Exception {
        sentenceService.startPractice(false, null);  // 녹음하지 않은 연습은 목록에 없다
        List<SentenceDto.Response> sentences = sentenceService.startPractice(true, MOVIES);
        Long second = sentences.get(1).getSentenceId();
        allGood();
        sentenceService.analyzeRecording(second, ENGLISH, AUDIO);

        SentenceDto.PracticeSummaryResponse summary = sentenceService.getPractices().getFirst();
        assertThat(sentenceService.getPractices()).hasSize(1);
        assertThat(summary.getSentenceCount()).isEqualTo(5);
        assertThat(summary.getRecordedCount()).isEqualTo(1);
        assertThat(summary.isBeginnerMode()).isTrue();
        assertThat(summary.getTopic()).isEqualTo(ExamTopic.MOVIES.getLabel());
        assertThat(summary.getStartedTime()).isNotNull();

        List<SentenceDto.DetailResponse> detail = sentenceService.getPracticeDetail(summary.getPracticeId()).getSentences();
        assertThat(detail).extracting(SentenceDto.DetailResponse::getSentenceId)
                .containsExactlyElementsOf(sentences.stream().map(SentenceDto.Response::getSentenceId).toList());
        assertThat(detail.getFirst().getFeedback()).isNull();
        assertThat(detail.getFirst().getExpressions()).extracting(SentenceDto.ExpressionResponse::getExpression).containsExactly("watch movies");
        assertThat(detail.getFirst().getPrepositions()).extracting(SentenceDto.ExpressionResponse::getExpression).containsExactly("watch movies");
        assertThat(detail.get(1).getFeedback().getFeedback()).isEqualTo("좋아요.");
        assertThat(detail.get(1).getFeedback().getWords()).extracting(SentenceDto.WordResponse::getWord)
                .containsExactly("I", "watch", "movies.");
        assertThat(sentenceService.getAudio(second).getResource().getContentAsByteArray()).containsExactly(1, 2, 3);
        assertThat(sentenceService.getAudio(second).getContentType()).isEqualTo("audio/wav");
    }

    @Test
    void 다시_녹음하면_새_녹음으로_바뀌고_이전_파일은_지워진다() throws Exception {
        Long sentenceId = newSentenceId();
        allGood();
        sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO);
        Resource old = sentenceService.getAudio(sentenceId).getResource();

        sentenceService.analyzeRecording(sentenceId, ENGLISH, new MockMultipartFile("audio", "b.wav", "audio/wav", new byte[]{9}));

        assertThat(sentenceService.getAudio(sentenceId).getResource().getContentAsByteArray()).containsExactly(9);
        assertThat(old.exists()).isFalse();
    }

    @Test
    void 분석에_실패하면_이전_피드백과_녹음이_그대로_남는다() throws Exception {
        Long sentenceId = newSentenceId();
        allGood();
        sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO);
        analysisReturns();
        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO)).isInstanceOf(GeminiException.class);
        assertThat(sentenceService.getAudio(sentenceId).getResource().getContentAsByteArray()).containsExactly(1, 2, 3);
    }

    @Test
    void 남의_연습과_녹음은_보이지_않고_녹음이_없으면_404() {
        Long sentenceId = newSentenceId();
        assertThatThrownBy(() -> sentenceService.getAudio(sentenceId)).isInstanceOf(NotFoundException.class);
        allGood();
        sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO);
        Long practiceId = sentenceService.getPractices().getFirst().getPracticeId();

        TestLogin.loginAsNewUser(userRepository);
        assertThat(sentenceService.getPractices()).isEmpty();
        assertThatThrownBy(() -> sentenceService.getPracticeDetail(practiceId)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> sentenceService.getAudio(sentenceId)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void 남의_예문이면_404() {
        Long sentenceId = newSentenceId();
        TestLogin.loginAsNewUser(userRepository);
        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, ENGLISH, AUDIO)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void 비었거나_오디오가_아닌_파일은_Gemini에_보내지_않는다() {
        assertThatThrownBy(() -> sentenceService.analyzeRecording(1L, ENGLISH, new MockMultipartFile("audio", new byte[0])))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> sentenceService.analyzeRecording(1L, ENGLISH, new MockMultipartFile("audio", "a.txt", "text/plain", new byte[]{1})))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(geminiService);
    }

    @Test
    void 단어가_같은_다른_어순만_정답으로_인정한다() {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList()))
                .thenReturn(List.of(new GeminiDto.GeneratedSentence("나는 자주 영화를 봐.", "I frequently watch movies.", Arrays.asList(
                        "Frequently, I watch movies.", "I watch  movies frequently.", // 인정
                        "I often watch movies.", "I watch movies.", "I Frequently watch movies", null), null, null))); // 단어가 다르거나 정답과 같음

        SentenceDto.Response sentence = sentenceService.startPractice(false, MOVIES).getFirst();

        assertThat(sentence.getAlternatives()).containsExactly("Frequently, I watch movies.", "I watch movies frequently.");
        assertThat(sentence.getExpressions()).isEmpty();
    }

    @Test
    void 중간에_잘렸거나_예문에_없는_전치사_구절은_빼고_보여_준다() {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList()))
                .thenReturn(List.of(new GeminiDto.GeneratedSentence("부산에서 서울까지 기차를 탔어.", "I took a train from Busan to Seoul.", List.of(), List.of(), List.of(
                        new GeminiDto.GeneratedExpression("from Busan to", "부산에서 서울까지", ""),
                        new GeminiDto.GeneratedExpression("from Busan to Seoul", "부산에서 서울까지", ""),
                        new GeminiDto.GeneratedExpression("by train", "기차로", ""),
                        new GeminiDto.GeneratedExpression("~", "글자 없음", "")))));

        SentenceDto.Response sentence = sentenceService.startPractice(false, MOVIES).getFirst();

        assertThat(sentence.getPrepositions()).extracting(SentenceDto.ExpressionResponse::getExpression).containsExactly("from Busan to Seoul");
    }

    @Test
    void 구절에_없는_전치사를_설명하면_빼고_보여_준다() {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList()))
                .thenReturn(List.of(new GeminiDto.GeneratedSentence("우리는 주말마다 거실 소파에서 영화를 봐.", "We watch movies on the sofa at home with friends.", List.of(), List.of(), List.of(
                        new GeminiDto.GeneratedExpression("on the sofa", "소파에서", "공간 안에 있을 때는 in을 써요."),
                        new GeminiDto.GeneratedExpression("at home", "집에서", "in이 아니라 at home으로 외워요."),
                        new GeminiDto.GeneratedExpression("with friends", "친구들과", "함께하는 사람을 말할 때 써요.")))));

        SentenceDto.Response sentence = sentenceService.startPractice(false, MOVIES).getFirst();

        assertThat(sentence.getPrepositions()).extracting(SentenceDto.ExpressionResponse::getExpression).containsExactly("at home", "with friends");
    }

    @Test
    void 다른_어순으로_맞췄으면_그_어순으로_피드백한다() {
        when(geminiService.generateSentences(anyInt(), anyBoolean(), any(), anyList()))
                .thenReturn(List.of(new GeminiDto.GeneratedSentence("영화 자주 봐.", "Frequently watch movies.", List.of("Watch movies frequently."), null, null)));
        Long sentenceId = newSentenceId();
        allGood();

        SentenceDto.FeedbackResponse feedback = sentenceService.analyzeRecording(sentenceId, "Watch movies frequently.", AUDIO);

        assertThat(feedback.getWords()).extracting(SentenceDto.WordResponse::getWord).containsExactly("Watch", "movies", "frequently.");
        verify(geminiService).analyzeSentence(eq(List.of("Watch", "movies", "frequently.")), any(), any());
        assertThatThrownBy(() -> sentenceService.analyzeRecording(sentenceId, "Movies watch frequently.", AUDIO))
                .isInstanceOf(BadRequestException.class);
    }

    private Long newSentenceId() {
        return sentenceService.startPractice(false, MOVIES).getFirst().getSentenceId();
    }

    private void allGood() {
        analysisReturns(new GeminiDto.WordAnalysis(1, "GOOD", "I", ""), new GeminiDto.WordAnalysis(2, "GOOD", "watch", ""),
                new GeminiDto.WordAnalysis(3, "GOOD", "movies", ""));
    }

    private void analysisReturns(GeminiDto.WordAnalysis... words) {
        when(geminiService.analyzeSentence(anyList(), any(), any()))
                .thenReturn(new GeminiDto.SentenceAnalysis("I wash", List.of(words), "좋아요."));
    }
}
