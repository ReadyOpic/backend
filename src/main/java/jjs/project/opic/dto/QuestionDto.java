package jjs.project.opic.dto;

import jjs.project.opic.domain.Question;
import lombok.Getter;

public class QuestionDto {

    // ======== < Response DTO > ======== //

    // 시험 화면에 보여 줄 문제 1개
    @Getter
    public static class Response {

        private final Long questionId;
        private final int orderNumber;
        private final String type;
        private final String content;
        // 초보자 모드가 아니면 null
        private final String sampleAnswer;

        public Response(Long questionId, int orderNumber, String type, String content, String sampleAnswer) {
            this.questionId = questionId;
            this.orderNumber = orderNumber;
            this.type = type;
            this.content = content;
            this.sampleAnswer = sampleAnswer;
        }

        public static Response from(Question q) {
            return new Response(q.getId(), q.getOrderNumber(), q.getType(), q.getContent(), q.getSampleAnswer());
        }
    }
}
