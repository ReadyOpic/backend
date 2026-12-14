package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Gemini가 답변 1개를 분석한 결과.
 * 초보자 모드에서는 grammarFeedback, improvedAnswer가 null이고 pauseFeedback이 채워진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class AnswerAnalysis {

    private String transcript;
    private String grammarFeedback;
    private String deliveryFeedback;
    private String pauseFeedback;
    private String improvedAnswer;
    private Integer score;

    public AnswerAnalysis(
            String transcript,
            String grammarFeedback,
            String deliveryFeedback,
            String pauseFeedback,
            String improvedAnswer,
            Integer score) {
        this.transcript = transcript;
        this.grammarFeedback = grammarFeedback;
        this.deliveryFeedback = deliveryFeedback;
        this.pauseFeedback = pauseFeedback;
        this.improvedAnswer = improvedAnswer;
        this.score = score;
    }
}
