package jjs.project.opic.dto;

import lombok.Getter;

import java.util.List;

/** 중간에 나온 회차를 이어서 풀 때 필요한 정보. 화면은 ExamStartResponse처럼 그대로 시험 화면에 넘긴다. */
@Getter
public class UnfinishedExamResponse {

    private final Long sessionId;
    private final boolean beginnerMode;
    /** 주제별 연습 모드로 고른 주제의 이름 (전체/랜덤이면 null) */
    private final String topic;
    private final List<QuestionDto> questions;
    /** 녹음해 둔 문제 수 */
    private final int answeredCount;
    /** 이어서 풀 문제의 위치 (0부터). 문제 수와 같으면 모든 문제를 녹음한 상태라 끝내기만 남았다. */
    private final int startIndex;

    public UnfinishedExamResponse(Long sessionId, boolean beginnerMode, List<QuestionDto> questions,
                                  int answeredCount, int startIndex) {
        this(sessionId, beginnerMode, null, questions, answeredCount, startIndex);
    }

    public UnfinishedExamResponse(Long sessionId, boolean beginnerMode, String topic, List<QuestionDto> questions,
                                  int answeredCount, int startIndex) {
        this.sessionId = sessionId;
        this.beginnerMode = beginnerMode;
        this.topic = topic;
        this.questions = questions;
        this.answeredCount = answeredCount;
        this.startIndex = startIndex;
    }
}
