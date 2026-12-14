package jjs.project.opic.dto;

import jjs.project.opic.domain.Question;

import lombok.Getter;

@Getter
public class QuestionDto {

    private final Long questionId;
    private final int orderNo;
    private final String type;
    private final String content;
    /** 초보자 모드가 아니면 null */
    private final String sampleAnswer;

    public QuestionDto(Long questionId, int orderNo, String type, String content, String sampleAnswer) {
        this.questionId = questionId;
        this.orderNo = orderNo;
        this.type = type;
        this.content = content;
        this.sampleAnswer = sampleAnswer;
    }

    public static QuestionDto from(Question q) {
        return new QuestionDto(q.getId(), q.getOrderNo(), q.getType(), q.getContent(), q.getSampleAnswer());
    }
}
