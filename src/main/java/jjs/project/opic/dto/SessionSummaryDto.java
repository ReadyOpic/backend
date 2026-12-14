package jjs.project.opic.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/** 마이페이지 회차 목록의 한 줄 */
@Getter
public class SessionSummaryDto {

    private final Long sessionId;
    private final Integer roundNo;
    private final LocalDateTime startedAt;
    private final LocalDateTime completedAt;
    private final boolean beginnerMode;
    private final String estimatedLevel;

    @Builder
    public SessionSummaryDto(
            Long sessionId,
            Integer roundNo,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            boolean beginnerMode,
            String estimatedLevel) {
        this.sessionId = sessionId;
        this.roundNo = roundNo;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.beginnerMode = beginnerMode;
        this.estimatedLevel = estimatedLevel;
    }
}
