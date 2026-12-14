package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Gemini 종합 피드백 결과 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class OverallFeedback {

    private String estimatedLevel;
    private String feedback;

    public OverallFeedback(String estimatedLevel, String feedback) {
        this.estimatedLevel = estimatedLevel;
        this.feedback = feedback;
    }
}
