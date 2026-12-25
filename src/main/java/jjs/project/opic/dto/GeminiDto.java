package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

// Gemini가 JSON으로 돌려주는 결과를 받는 DTO들
public class GeminiDto {

    // ======== < Response DTO > ======== //

    // Gemini가 생성한 문제 1개
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class GeneratedQuestion {

        private String type;
        private String content;
        // 초보자 모드일 때만 채워진다.
        private String sampleAnswer;

        public GeneratedQuestion(String type, String content) {
            this(type, content, null);
        }

        public GeneratedQuestion(String type, String content, String sampleAnswer) {
            this.type = type;
            this.content = content;
            this.sampleAnswer = sampleAnswer;
        }
    }

    // Gemini 문제 생성 응답
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class GeneratedQuestionList {

        private List<GeneratedQuestion> questions;

        public GeneratedQuestionList(List<GeneratedQuestion> questions) {
            this.questions = questions;
        }
    }

    // Gemini가 답변 1개를 분석한 결과.
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class AnswerAnalysis {

        private String transcript;
        private String grammarFeedback;
        private String deliveryFeedback;
        private String pauseFeedback;
        private String improvedAnswer;
        // 초보자 모드에서는 오지 않는다.
        private List<AnswerIssue> issues;
        private Integer score;

        public AnswerAnalysis(String transcript, String grammarFeedback, String deliveryFeedback, String pauseFeedback, String improvedAnswer, Integer score) {
            this(transcript, grammarFeedback, deliveryFeedback, pauseFeedback, improvedAnswer, null, score);
        }

        public AnswerAnalysis(String transcript, String grammarFeedback, String deliveryFeedback, String pauseFeedback, String improvedAnswer,
                              List<AnswerIssue> issues, Integer score) {
            this.transcript = transcript;
            this.grammarFeedback = grammarFeedback;
            this.deliveryFeedback = deliveryFeedback;
            this.pauseFeedback = pauseFeedback;
            this.improvedAnswer = improvedAnswer;
            this.issues = issues;
            this.score = score;
        }
    }

    // 답변 원문에서 틀리거나 어색한 부분 1개
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class AnswerIssue {

        private String original;     // 원문 표현 그대로
        private String sentence;     // 그 표현이 들어 있는 원문 문장 (같은 단어가 여러 번 나올 때 구분용)
        private String type;         // HighlightType 이름. 모르는 값이 와도 분석이 실패하지 않게 문자열로 받는다.
        private String correction;
        private String explanation;

        public AnswerIssue(String original, String sentence, String type, String correction, String explanation) {
            this.original = original;
            this.sentence = sentence;
            this.type = type;
            this.correction = correction;
            this.explanation = explanation;
        }
    }

    // Gemini 종합 피드백 결과
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class OverallFeedback {

        private String estimatedLevel;
        private String feedback;

        public OverallFeedback(String estimatedLevel, String feedback) {
            this.estimatedLevel = estimatedLevel;
            this.feedback = feedback;
        }
    }
}
