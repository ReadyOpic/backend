package jjs.project.opic.dto;

import lombok.Getter;

import java.util.List;

@Getter
public class ExamStartResponse {

    private final Long sessionId;
    private final boolean beginnerMode;
    private final List<QuestionDto> questions;

    public ExamStartResponse(Long sessionId, boolean beginnerMode, List<QuestionDto> questions) {
        this.sessionId = sessionId;
        this.beginnerMode = beginnerMode;
        this.questions = questions;
    }
}
