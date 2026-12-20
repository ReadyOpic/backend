package jjs.project.opic.dto;

import lombok.Getter;

import java.util.List;

@Getter
public class ExamStartResponse {

    private final Long sessionId;
    private final boolean beginnerMode;
    /** 주제별 연습 모드로 고른 주제의 이름 (전체/랜덤이면 null) */
    private final String topic;
    private final List<QuestionDto> questions;

    public ExamStartResponse(Long sessionId, boolean beginnerMode, List<QuestionDto> questions) {
        this(sessionId, beginnerMode, null, questions);
    }

    public ExamStartResponse(Long sessionId, boolean beginnerMode, String topic, List<QuestionDto> questions) {
        this.sessionId = sessionId;
        this.beginnerMode = beginnerMode;
        this.topic = topic;
        this.questions = questions;
    }
}
