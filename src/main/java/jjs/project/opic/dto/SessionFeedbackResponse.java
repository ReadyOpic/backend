package jjs.project.opic.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
public class SessionFeedbackResponse {

    private final Long sessionId;
    private final Integer roundNo;
    private final LocalDateTime startedAt;
    private final LocalDateTime completedAt;
    private final boolean beginnerMode;
    private final String estimatedLevel;
    private final String overallFeedback;
    private final List<AnswerFeedbackDto> answers;

    @Builder
    public SessionFeedbackResponse(
            Long sessionId,
            Integer roundNo,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            boolean beginnerMode,
            String estimatedLevel,
            String overallFeedback,
            List<AnswerFeedbackDto> answers) {
        this.sessionId = sessionId;
        this.roundNo = roundNo;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.beginnerMode = beginnerMode;
        this.estimatedLevel = estimatedLevel;
        this.overallFeedback = overallFeedback;
        this.answers = answers;
    }
}
