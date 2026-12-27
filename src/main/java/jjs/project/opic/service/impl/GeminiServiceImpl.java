package jjs.project.opic.service.impl;

import com.google.genai.Client;
import com.google.genai.errors.ApiException;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.Part;
import jakarta.annotation.PreDestroy;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.exception.GeminiException;
import jjs.project.opic.service.GeminiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

// Gemini API 호출 모음. 외부 API만 부르고 DB를 쓰지 않아 트랜잭션 없이(NOT_SUPPORTED) 실행
@Slf4j
@Service
public class GeminiServiceImpl implements GeminiService {

    private static final int MAX_ATTEMPTS = 3;
    // 라이브러리 기본값은 무제한이라, 응답이 안 오면 분석 스레드(2개)가 영원히 묶인다
    private static final int TIMEOUT_MS = 100_000;

    private final String apiKey;
    private final String model;
    private final ObjectMapper objectMapper;
    private volatile Client client;

    public GeminiServiceImpl(@Value("${gemini.api-key}") String apiKey,
                             @Value("${gemini.model}") String model,
                             ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.objectMapper = objectMapper;
    }

    // ========== 문제 생성 ========== //

    private static final String QUESTION_PROMPT = """
            You are an OPIc (Oral Proficiency Interview - computer) English test designer.
            Create %d OPIc questions in English for one practice test, in this order:
            1. Self-introduction ("Let's start the interview. Tell me something about yourself.")
            2-4. One survey topic (e.g. home, music, movies, parks, travel, cafes): describe it, your routine, and a memorable past experience.
            5-7. A different topic, same pattern (description, comparison or change over time, past experience).
            8-9. Role-play: ask the examiner 3-4 questions about a situation, then solve a problem in that situation.
            10. An advanced question about a social issue or trend related to one of the topics.
            Write each question the way the OPIc avatar speaks: natural, 2-4 sentences.
            "type" is a short Korean label such as 자기소개, 묘사, 루틴, 과거 경험, 비교, 롤플레이-질문, 롤플레이-문제해결, 사회 이슈.
            Pick different topics every time; this is call id %d.
            """;

    // 초보자 모드: 문제마다 따라 읽을 영어 예시 답안도 같이 만듦 (교과서 문장이 아니라 실제 말하듯 자연스러운 구어체로)
    // 67번째 줄: 초보자 모드 예답 단어 수 설정.
    private static final String BEGINNER_QUESTION_ADDON = """

            Beginner mode: for every question also write "sampleAnswer", an English model answer that a learner will read aloud.
            - About 200 words (between 190 and 210), about 1 minute 30 seconds when read aloud, in easy words a beginner can say. 
            - Write it the way an ordinary person would actually answer this question out loud, in the first person,
              about their own life. Plain, simple spoken English: contractions, short sentences, concrete details.
            - It should not sound like a textbook or an essay (no "Furthermore", "Moreover", "In conclusion" and the like).
            - It should not sound like someone performing casualness either. Do not add fillers, tag questions or
              casual catchphrases for effect. A plain, sincere answer is the most natural.
            - Mark natural pause points (phrase breaks) with " / " inside the text, for example:
              "I usually go to the park near my house / and walk for about thirty minutes."
              Put a mark before conjunctions such as and / but / because / so when they join phrases or clauses,
              after introductory phrases, and between meaning groups. Do not put a mark after every word.
            - Plain text only, no markdown, no numbering.
            """;

    // 주제 하나만 고른 경우: 10문제 모두 그 주제로만 만듦
    private static final String TOPIC_QUESTION_ADDON = """

            Topic practice mode: ALL %d questions must be about this one topic: %s.
            Ignore the "different topic" instructions above. Keep the same order of question types
            (warm-up about the topic, description, routine, past experience, comparison or change, role-play, advanced issue),
            but every question, including the role-play and the advanced question, must stay on this topic.
            Vary the angle of each question so they do not repeat.
            """;

    // 주제를 여러 개 고른 경우: 실전 구성은 그대로 두고, 주제만 고른 목록 안에서 섞어 씀
    private static final String TOPICS_QUESTION_ADDON = """

            Topic practice mode: the learner selected only these topics: %s.
            Every question (2-10, including the role-play and the advanced question) must be about one of these topics only.
            Spread the questions over the selected topics as evenly as possible, and keep the pattern
            (description, routine, past experience, comparison or change over time) within each topic.
            Vary the angle of each question so they do not repeat.
            """;

    private static final Map<String, Object> QUESTIONS_SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "questions", Map.of(
                            "type", "array",
                            "items", Map.of(
                                    "type", "object",
                                    "properties", Map.of(
                                            "type", Map.of("type", "string"),
                                            "content", Map.of("type", "string")),
                                    "required", List.of("type", "content")))),
            "required", List.of("questions"));

    private static final Map<String, Object> BEGINNER_QUESTIONS_SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "questions", Map.of(
                            "type", "array",
                            "items", Map.of(
                                    "type", "object",
                                    "properties", Map.of(
                                            "type", Map.of("type", "string"),
                                            "content", Map.of("type", "string"),
                                            "sampleAnswer", Map.of("type", "string")),
                                    "required", List.of("type", "content", "sampleAnswer")))),
            "required", List.of("questions"));

    // OPIc 문제 생성
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public List<GeminiDto.GeneratedQuestion> generateQuestions(int count, boolean beginnerMode, List<ExamTopic> topics) {
        String prompt = QUESTION_PROMPT.formatted(count, System.nanoTime())
                + topicAddon(count, topics)
                + (beginnerMode ? BEGINNER_QUESTION_ADDON : "");
        GeminiDto.GeneratedQuestionList result = callJson(Content.fromParts(Part.fromText(prompt)),
                beginnerMode ? BEGINNER_QUESTIONS_SCHEMA : QUESTIONS_SCHEMA, GeminiDto.GeneratedQuestionList.class);
        if (result.getQuestions() == null || result.getQuestions().size() < count
                || result.getQuestions().stream().anyMatch(q -> q.getContent() == null || q.getContent().isBlank())) {
            throw new GeminiException("Gemini가 문제를 충분히 만들지 못했습니다.", null);
        }
        List<GeminiDto.GeneratedQuestion> questions = result.getQuestions().subList(0, count);
        if (beginnerMode && questions.stream()
                .anyMatch(q -> q.getSampleAnswer() == null || q.getSampleAnswer().isBlank())) {
            throw new GeminiException("Gemini가 예시 답안을 모두 만들지 못했습니다.", null);
        }
        return questions;
    }

    private static String topicAddon(int count, List<ExamTopic> topics) {
        if (topics == null || topics.isEmpty()) {
            return "";
        }
        List<String> prompts = topics.stream().distinct().map(ExamTopic::getPrompt).toList();
        if (prompts.size() == 1) {
            return TOPIC_QUESTION_ADDON.formatted(count, prompts.getFirst());
        }
        return TOPICS_QUESTION_ADDON.formatted(String.join("; ", prompts));
    }

    // ========== 답변 분석 ========== //

    private static final String ANALYSIS_PROMPT = """
            You are an expert OPIc rater and English speaking coach for a Korean learner.
            The attached audio is the learner's spoken answer to this OPIc question:
            "%s"

            Listen carefully to the audio and return:
            - transcript: exactly what the learner said, in English, including fillers (um, uh) and self-corrections. If the audio is silent or unintelligible, say so.
            - grammarFeedback (Korean): grammar, vocabulary and sentence-structure mistakes. Quote the original phrase and give the corrected version. Also mention whether the answer actually addressed the question.
            - deliveryFeedback (Korean): voice tone and confidence, intonation, pronunciation of specific words, speaking pace, pauses and fillers, fluency. Be concrete, based on what you hear.
            - improvedAnswer (English): a natural, improved version of the learner's own answer at about IH-AL level, keeping their ideas.
            - issues: the parts of the transcript to highlight for the learner, in order, at most 10, most important ones only.
              Return an empty list if there is nothing worth fixing. For each issue:
              - original: the words exactly as they appear in your transcript, copied character by character.
                Keep it as short as possible (usually 1-4 words). Quote a whole sentence only when the whole sentence is awkward.
              - sentence: the full transcript sentence that contains "original", also copied exactly.
              - type: exactly one of these three:
                "TENSE" only if the time of the verb is wrong (e.g. "go" -> "went" when talking about yesterday).
                "PLURAL" if singular/plural is wrong: noun number (e.g. "two friend" -> "two friends", "many book" -> "many books")
                or subject-verb agreement (e.g. "she go" -> "she goes", "there is many" -> "there are many").
                A verb that only needs to agree with its subject is "PLURAL", never "TENSE".
                "AWKWARD" for any other wrong or unnatural word, grammar or sentence.
                If one word has both a tense and a singular/plural problem, use "TENSE".
              - correction (English): what to say instead of "original", so that it fits in the same place.
              - explanation (Korean): one short, friendly sentence on why, e.g. "어제 있었던 일이라 과거형으로 말해야 해요."
              Do not report fillers (um, uh), repeated words, self-corrections or pronunciation here.
            - score: 1-100 for this answer as an OPIc rater would judge it.
            """;

    // 초보자 모드 분석: 문법이 아니라 발음, 톤, 끊어 읽기를 봄 (쉬는 위치는 대략적인 판단)
    private static final String BEGINNER_ANALYSIS_PROMPT = """
            You are a friendly English pronunciation and reading-rhythm coach for a Korean beginner.
            The learner was asked this question:
            "%s"
            and was practicing by reading / following this model answer aloud ("/" marks the recommended pause points):
            "%s"

            The attached audio is what the learner said. Listen carefully and return:
            - transcript: exactly what the learner said, in English. If the audio is silent or unintelligible, say so.
            - deliveryFeedback (Korean): pronunciation and tone. Name specific words that sounded unclear or wrong and how to say them,
              and comment on intonation, stress, speed and confidence. Be concrete and encouraging. Do not comment on grammar or content.
            - pauseFeedback (Korean): where the learner paused or did not pause compared with natural phrasing.
              Point out concrete places by quoting the words, e.g. "'A and B'는 A까지 읽고 잠깐 쉰 뒤 'and B'로 이어가는 게 자연스러운데,
              한 번에 이어 읽어서 어색하게 들렸어요" or the opposite (pausing in the middle of a phrase).
              Use the model answer's "/" marks as the reference. Say which places were natural, too.
              Only mention pauses you can actually hear; if you are not sure about a spot, say so instead of guessing.
            - score: 1-100 for how natural the pronunciation, tone and phrasing sounded.
            """;

    private static final Map<String, Object> BEGINNER_ANALYSIS_SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "transcript", Map.of("type", "string"),
                    "deliveryFeedback", Map.of("type", "string"),
                    "pauseFeedback", Map.of("type", "string"),
                    "score", Map.of("type", "integer")),
            "required", List.of("transcript", "deliveryFeedback", "pauseFeedback", "score"));

    private static final Map<String, Object> ISSUE_SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "original", Map.of("type", "string"),
                    "sentence", Map.of("type", "string"),
                    "type", Map.of("type", "string", "enum", Arrays.stream(HighlightType.values()).map(Enum::name).toList()),
                    "correction", Map.of("type", "string"),
                    "explanation", Map.of("type", "string")),
            "required", List.of("original", "sentence", "type", "correction", "explanation"));

    private static final Map<String, Object> ANALYSIS_SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "transcript", Map.of("type", "string"),
                    "grammarFeedback", Map.of("type", "string"),
                    "deliveryFeedback", Map.of("type", "string"),
                    "improvedAnswer", Map.of("type", "string"),
                    "issues", Map.of("type", "array", "items", ISSUE_SCHEMA),
                    "score", Map.of("type", "integer")),
            "required", List.of("transcript", "grammarFeedback", "deliveryFeedback", "improvedAnswer", "issues", "score"));

    // 녹음 하나를 듣고 받아쓰기, 피드백, 점수 만들기
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public GeminiDto.AnswerAnalysis analyzeAnswer(String question, String sampleAnswer, byte[] audio, String mimeType) {
        boolean beginner = sampleAnswer != null && !sampleAnswer.isBlank();
        String prompt = beginner
                ? BEGINNER_ANALYSIS_PROMPT.formatted(question, sampleAnswer)
                : ANALYSIS_PROMPT.formatted(question);
        Content content = Content.fromParts(Part.fromText(prompt), Part.fromBytes(audio, mimeType));
        return callJson(content, beginner ? BEGINNER_ANALYSIS_SCHEMA : ANALYSIS_SCHEMA, GeminiDto.AnswerAnalysis.class);
    }

    // ========== 종합 피드백 ========== //

    private static final String SUMMARY_PROMPT = """
            You are an expert OPIc rater. Below are a Korean learner's 10 answers from one OPIc practice test,
            each with its question, transcript, per-answer feedback and score.

            %s

            Return:
            - estimatedLevel: the overall OPIc grade, one of NL, NM, NH, IL, IM1, IM2, IM3, IH, AL.
            - feedback (Korean, plain text without markdown, about 8-12 sentences, it will be read aloud):
              overall impression, recurring grammar habits, voice tone / pronunciation / fluency patterns,
              strongest and weakest answers, and the 3 most important things to practice before the next test.
            """;

    private static final String BEGINNER_SUMMARY_PROMPT = """
            You are a friendly English pronunciation coach. Below are a Korean beginner's 10 read-aloud practice answers,
            each with its question, model answer, transcript and per-answer feedback on pronunciation, tone and pauses.

            %s

            Return feedback (Korean, plain text without markdown, about 6-10 sentences, it will be read aloud):
            overall impression, recurring pronunciation and tone habits, how well the learner paused and grouped words
            (for example connecting phrases like "A and B"), what went well, and the 3 most important things to practice next.
            Do not give an OPIc grade. Set estimatedLevel to an empty string.
            """;

    private static final Map<String, Object> SUMMARY_SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "estimatedLevel", Map.of("type", "string"),
                    "feedback", Map.of("type", "string")),
            "required", List.of("estimatedLevel", "feedback"));

    // 문제별 결과를 모아 종합 피드백과 예상 등급 만들기
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public GeminiDto.OverallFeedback summarize(String answersReport, boolean beginnerMode) {
        String prompt = (beginnerMode ? BEGINNER_SUMMARY_PROMPT : SUMMARY_PROMPT).formatted(answersReport);
        GeminiDto.OverallFeedback result = callJson(Content.fromParts(Part.fromText(prompt)), SUMMARY_SCHEMA,
                GeminiDto.OverallFeedback.class);
        if (beginnerMode) {
            return new GeminiDto.OverallFeedback(null, result.getFeedback()); // 초보자 모드는 등급을 매기지 않음
        }
        return result;
    }

    // ========== 유틸성 메소드 ========== //

    // Gemini를 호출하고 JSON 응답을 type 객체로 바꿈
    private <T> T callJson(Content content, Map<String, Object> schema, Class<T> type) {
        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .responseJsonSchema(schema)
                .build();
        GenerateContentResponse response = withRetry(() -> client().models.generateContent(model, content, config));
        String json = response.text();
        if (json == null || json.isBlank()) {
            throw new GeminiException("Gemini 응답이 비어 있습니다.", null);
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (RuntimeException e) {
            throw new GeminiException("Gemini 응답을 해석하지 못했습니다.", e);
        }
    }

    // 429(요청 한도), 5xx 같은 일시적 오류는 잠깐 기다렸다가 최대 3번 시도
    private <T> T withRetry(Supplier<T> call) {
        for (int attempt = 1; ; attempt++) {
            try {
                return call.get();
            } catch (ApiException e) {
                boolean retryable = e.code() == 429 || e.code() >= 500;
                if (!retryable || attempt >= MAX_ATTEMPTS) {
                    throw new GeminiException("Gemini 호출 실패 (" + e.code() + "): " + e.message(), e);
                }
                log.warn("Gemini {} error, retry {}/{}", e.code(), attempt, MAX_ATTEMPTS);
                sleep(attempt * 5_000L);
            } catch (GeminiException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new GeminiException("Gemini 호출 실패: " + e.getMessage(), e);
            }
        }
    }

    // Gemini 클라이언트는 처음 쓸 때 한 번만 만듦
    private Client client() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    if (apiKey == null || apiKey.isBlank()) {
                        throw new GeminiException("GEMINI_API_KEY 환경변수가 설정되지 않았습니다.", null);
                    }
                    client = Client.builder().apiKey(apiKey)
                            .httpOptions(HttpOptions.builder().timeout(TIMEOUT_MS).build())
                            .build();
                }
            }
        }
        return client;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeminiException("중단되었습니다.", e);
        }
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }
}
