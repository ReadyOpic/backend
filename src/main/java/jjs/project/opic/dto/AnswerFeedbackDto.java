package jjs.project.opic.dto;

import jjs.project.opic.domain.enums.AnswerStatus;

import lombok.Builder;
import lombok.Getter;

/** 문제 1개에 대한 정보: 제시된 문제(예문) + 내 답변 전사 + 피드백. 답변이 없으면 answer 관련 값은 null. */
@Getter
public class AnswerFeedbackDto {

    private final Long questionId;
    private final int orderNo;
    private final String questionType;
    private final String question;
    /** 초보자 모드의 영어 예시 답안. 아니면 null */
    private final String sampleAnswer;
    private final Long answerId;
    private final AnswerStatus status;
    private final String transcript;
    private final String grammarFeedback;
    private final String deliveryFeedback;
    private final String pauseFeedback;
    private final String improvedAnswer;
    private final Integer score;

    @Builder
    public AnswerFeedbackDto(
            Long questionId,
            int orderNo,
            String questionType,
            String question,
            String sampleAnswer,
            Long answerId,
            AnswerStatus status,
            String transcript,
            String grammarFeedback,
            String deliveryFeedback,
            String pauseFeedback,
            String improvedAnswer,
            Integer score) {
        this.questionId = questionId;
        this.orderNo = orderNo;
        this.questionType = questionType;
        this.question = question;
        this.sampleAnswer = sampleAnswer;
        this.answerId = answerId;
        this.status = status;
        this.transcript = transcript;
        this.grammarFeedback = grammarFeedback;
        this.deliveryFeedback = deliveryFeedback;
        this.pauseFeedback = pauseFeedback;
        this.improvedAnswer = improvedAnswer;
        this.score = score;
    }
}
