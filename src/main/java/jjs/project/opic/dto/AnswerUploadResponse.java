package jjs.project.opic.dto;

import jjs.project.opic.domain.enums.AnswerStatus;

import lombok.Getter;

@Getter
public class AnswerUploadResponse {

    private final Long answerId;
    private final Long questionId;
    private final AnswerStatus status;

    public AnswerUploadResponse(Long answerId, Long questionId, AnswerStatus status) {
        this.answerId = answerId;
        this.questionId = questionId;
        this.status = status;
    }
}
