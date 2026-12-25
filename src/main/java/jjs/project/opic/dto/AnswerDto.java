package jjs.project.opic.dto;

import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.HighlightType;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.core.io.Resource;

import java.util.List;

public class AnswerDto {

    // ======== < Request DTO > ======== //

    // 답변 id 하나만 담는 요청 body
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class IdRequest {

        private Long answerId;

        public IdRequest(Long answerId) {
            this.answerId = answerId;
        }
    }


    // ======== < Response DTO > ======== //

    // 녹음 업로드 결과
    @Getter
    public static class UploadResponse {

        private final Long answerId;
        private final Long questionId;
        private final AnswerStatus status;

        public UploadResponse(Long answerId, Long questionId, AnswerStatus status) {
            this.answerId = answerId;
            this.questionId = questionId;
            this.status = status;
        }
    }

    // 문제 1개에 대한 정보: 제시된 문제(예문) + 내 답변 전사 + 피드백.
    @Getter
    public static class FeedbackResponse {

        private final Long questionId;
        private final int orderNumber;
        private final String questionType;
        private final String question;
        // 초보자 모드의 영어 예시 답안.
        private final String sampleAnswer;
        private final Long answerId;
        private final AnswerStatus status;
        private final String transcript;
        private final String grammarFeedback;
        private final String deliveryFeedback;
        private final String pauseFeedback;
        private final String improvedAnswer;
        // transcript에서 색으로 표시할 부분들 (없으면 빈 목록)
        private final List<HighlightResponse> highlights;
        private final Integer score;

        @Builder
        public FeedbackResponse(Long questionId, int orderNumber, String questionType, String question, String sampleAnswer, Long answerId, AnswerStatus status,
                                String transcript, String grammarFeedback, String deliveryFeedback, String pauseFeedback, String improvedAnswer,
                                List<HighlightResponse> highlights, Integer score) {

            this.questionId = questionId;
            this.orderNumber = orderNumber;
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
            this.highlights = highlights == null ? List.of() : highlights;
            this.score = score;
        }
    }

    // 답변 원문에서 고칠 부분 하나: 종류(시제 / 어색함), 위치, 고친 표현, 설명
    @Getter
    public static class HighlightResponse {

        private final HighlightType type;
        // transcript에서의 위치: start 이상 end 미만
        private final int start;
        private final int end;
        private final String correction;
        private final String explanation;

        public HighlightResponse(HighlightType type, int start, int end, String correction, String explanation) {
            this.type = type;
            this.start = start;
            this.end = end;
            this.correction = correction;
            this.explanation = explanation;
        }

        public static HighlightResponse from(Highlight highlight) {
            return new HighlightResponse(highlight.getType(), highlight.getStart(), highlight.getEnd(),
                    highlight.getCorrection(), highlight.getExplanation());
        }
    }

    // 녹음 파일 다운로드용
    @Getter
    public static class AudioFile {

        private final Resource resource;
        private final String contentType;

        public AudioFile(Resource resource, String contentType) {
            this.resource = resource;
            this.contentType = contentType;
        }
    }
}
