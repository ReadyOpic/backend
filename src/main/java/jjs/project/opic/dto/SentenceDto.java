package jjs.project.opic.dto;

import jjs.project.opic.domain.Sentence;
import jjs.project.opic.domain.SentencePractice;
import jjs.project.opic.domain.common.Expression;
import jjs.project.opic.domain.common.WordResult;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.WordStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public class SentenceDto {

    // ======== < Request DTO > ======== //

    // 문장 연습 시작 요청
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class StartRequest {

        // 켜면 더 짧고 쉬운 문장이 나온다.
        private boolean beginnerMode;
        // 고른 주제들 (비어 있으면 전체에서 랜덤)
        private List<ExamTopic> topics;

        public StartRequest(boolean beginnerMode, List<ExamTopic> topics) {
            this.beginnerMode = beginnerMode;
            this.topics = topics;
        }
    }

    // 예문 id 하나만 담는 요청 body
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class IdRequest {

        private Long sentenceId;

        public IdRequest(Long sentenceId) {
            this.sentenceId = sentenceId;
        }
    }

    // 연습 id 하나만 담는 요청 body
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class PracticeIdRequest {

        private Long practiceId;

        public PracticeIdRequest(Long practiceId) {
            this.practiceId = practiceId;
        }
    }


    // ======== < Response DTO > ======== //

    // 예문 하나. english를 공백으로 나누면 단어 조각이 된다.
    @Getter
    public static class Response {

        private final Long sentenceId;
        private final String korean;
        private final String english;
        // 정답으로 인정하는 다른 어순들 (단어는 english와 같다)
        private final List<String> alternatives;
        private final List<ExpressionResponse> expressions;
        // 핵심 전치사가 왜 그 자리인지
        private final List<ExpressionResponse> prepositions;

        public Response(Long sentenceId, String korean, String english, List<String> alternatives,
                        List<ExpressionResponse> expressions, List<ExpressionResponse> prepositions) {
            this.sentenceId = sentenceId;
            this.korean = korean;
            this.english = english;
            this.alternatives = alternatives;
            this.expressions = expressions;
            this.prepositions = prepositions;
        }

        public static Response from(Sentence sentence) {
            return new Response(sentence.getId(), sentence.getKorean(), sentence.getEnglish(), sentence.getAlternatives(),
                    ExpressionResponse.fromList(sentence.getExpressions()), ExpressionResponse.fromList(sentence.getPrepositions()));
        }
    }

    // 예문에 나온, 알아두면 좋은 표현(또는 전치사 설명) 하나
    @Getter
    public static class ExpressionResponse {

        private final String expression;
        private final String meaning;
        // 언제, 왜 쓰는지
        private final String explanation;

        public ExpressionResponse(String expression, String meaning, String explanation) {
            this.expression = expression;
            this.meaning = meaning;
            this.explanation = explanation;
        }

        public static List<ExpressionResponse> fromList(List<Expression> expressions) {
            return expressions.stream()
                    .map(e -> new ExpressionResponse(e.getExpression(), e.getMeaning(), e.getExplanation()))
                    .toList();
        }
    }

    // 녹음 하나의 피드백. words는 조각을 맞춘 문장의 단어 순서 그대로다.
    @Getter
    public static class FeedbackResponse {

        private final String transcript;
        private final List<WordResponse> words;
        private final String feedback;

        public FeedbackResponse(String transcript, List<WordResponse> words, String feedback) {
            this.transcript = transcript;
            this.words = words;
            this.feedback = feedback;
        }

        public static FeedbackResponse from(Sentence sentence) {
            return new FeedbackResponse(sentence.getTranscript(),
                    sentence.getWords().stream().map(WordResponse::from).toList(), sentence.getFeedback());
        }
    }

    // 단어 하나의 피드백
    @Getter
    public static class WordResponse {

        private final String word;
        private final WordStatus status;
        // 실제로 들린 말 (빼먹었으면 비어 있다)
        private final String heard;
        // 고칠 점 (잘 말했으면 비어 있다)
        private final String feedback;

        public WordResponse(String word, WordStatus status, String heard, String feedback) {
            this.word = word;
            this.status = status;
            this.heard = heard;
            this.feedback = feedback;
        }

        public static WordResponse from(WordResult word) {
            return new WordResponse(word.getWord(), word.getStatus(), word.getHeard(), word.getFeedback());
        }
    }

    // 마이페이지 목록의 연습 하나
    @Getter
    public static class PracticeSummaryResponse {

        private final Long practiceId;
        private final LocalDateTime startedTime;
        private final boolean beginnerMode;
        private final String topic;
        private final int sentenceCount;
        // 피드백까지 받은 문장 수
        private final int recordedCount;

        public PracticeSummaryResponse(Long practiceId, LocalDateTime startedTime, boolean beginnerMode, String topic,
                                       int sentenceCount, int recordedCount) {
            this.practiceId = practiceId;
            this.startedTime = startedTime;
            this.beginnerMode = beginnerMode;
            this.topic = topic;
            this.sentenceCount = sentenceCount;
            this.recordedCount = recordedCount;
        }

        public static PracticeSummaryResponse from(SentencePractice practice) {
            return new PracticeSummaryResponse(practice.getId(), practice.getCreatedTime(), practice.isBeginnerMode(),
                    practice.getTopicLabel(), practice.getSentences().size(),
                    (int) practice.getSentences().stream().filter(Sentence::isRecorded).count());
        }
    }

    // 연습 상세: 예문 5개와 피드백
    @Getter
    public static class PracticeDetailResponse {

        private final Long practiceId;
        private final LocalDateTime startedTime;
        private final boolean beginnerMode;
        private final String topic;
        private final List<DetailResponse> sentences;

        public PracticeDetailResponse(Long practiceId, LocalDateTime startedTime, boolean beginnerMode, String topic,
                                      List<DetailResponse> sentences) {
            this.practiceId = practiceId;
            this.startedTime = startedTime;
            this.beginnerMode = beginnerMode;
            this.topic = topic;
            this.sentences = sentences;
        }

        public static PracticeDetailResponse from(SentencePractice practice) {
            return new PracticeDetailResponse(practice.getId(), practice.getCreatedTime(), practice.isBeginnerMode(),
                    practice.getTopicLabel(), practice.getSentences().stream().map(DetailResponse::from).toList());
        }
    }

    // 연습 상세의 예문 하나
    @Getter
    public static class DetailResponse {

        private final Long sentenceId;
        private final String korean;
        private final String english;
        private final List<ExpressionResponse> expressions;
        // 핵심 전치사가 왜 그 자리인지
        private final List<ExpressionResponse> prepositions;
        // 피드백을 받지 않고 넘어간 문장이면 null
        private final FeedbackResponse feedback;

        public DetailResponse(Long sentenceId, String korean, String english, List<ExpressionResponse> expressions,
                              List<ExpressionResponse> prepositions, FeedbackResponse feedback) {
            this.sentenceId = sentenceId;
            this.korean = korean;
            this.english = english;
            this.expressions = expressions;
            this.prepositions = prepositions;
            this.feedback = feedback;
        }

        public static DetailResponse from(Sentence sentence) {
            return new DetailResponse(sentence.getId(), sentence.getKorean(), sentence.getEnglish(),
                    ExpressionResponse.fromList(sentence.getExpressions()), ExpressionResponse.fromList(sentence.getPrepositions()),
                    sentence.isRecorded() ? FeedbackResponse.from(sentence) : null);
        }
    }
}
