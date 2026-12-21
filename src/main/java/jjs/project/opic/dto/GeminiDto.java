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
        private Integer score;

        public AnswerAnalysis(String transcript, String grammarFeedback, String deliveryFeedback, String pauseFeedback, String improvedAnswer, Integer score) {
            this.transcript = transcript;
            this.grammarFeedback = grammarFeedback;
            this.deliveryFeedback = deliveryFeedback;
            this.pauseFeedback = pauseFeedback;
            this.improvedAnswer = improvedAnswer;
            this.score = score;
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
