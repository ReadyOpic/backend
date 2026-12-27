package jjs.project.opic.dto;

import jjs.project.opic.domain.MistakeNote;
import jjs.project.opic.domain.enums.HighlightType;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class MistakeNoteDto {

    // ======== < Request DTO > ======== //

    // 오답노트 목록 요청. type이 null이면 전체
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class ListRequest {

        private HighlightType type;

        public ListRequest(HighlightType type) {
            this.type = type;
        }
    }

    // 오답노트 id 하나만 담는 요청 body
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class IdRequest {

        private Long mistakeNoteId;

        public IdRequest(Long mistakeNoteId) {
            this.mistakeNoteId = mistakeNoteId;
        }
    }


    // ======== < Response DTO > ======== //

    // 오답노트의 표현 하나 (목록, 복습 카드 공용)
    @Getter
    public static class Response {

        private final Long mistakeNoteId;
        private final HighlightType type;
        private final String original;
        private final String correction;
        private final String explanation;
        private final String sentence;
        private final String question;
        private final int mistakeCount;
        private final int reviewCount;

        @Builder
        public Response(Long mistakeNoteId, HighlightType type, String original, String correction, String explanation,
                        String sentence, String question, int mistakeCount, int reviewCount) {

            this.mistakeNoteId = mistakeNoteId;
            this.type = type;
            this.original = original;
            this.correction = correction;
            this.explanation = explanation;
            this.sentence = sentence;
            this.question = question;
            this.mistakeCount = mistakeCount;
            this.reviewCount = reviewCount;
        }

        // question(LAZY)을 읽으므로 트랜잭션 안에서 호출해야 함
        public static Response from(MistakeNote mistakeNote) {
            return Response.builder()
                    .mistakeNoteId(mistakeNote.getId())
                    .type(mistakeNote.getType())
                    .original(mistakeNote.getOriginal())
                    .correction(mistakeNote.getCorrection())
                    .explanation(mistakeNote.getExplanation())
                    .sentence(mistakeNote.getSentence())
                    .question(mistakeNote.getQuestion().getContent())
                    .mistakeCount(mistakeNote.getMistakeCount())
                    .reviewCount(mistakeNote.getReviewCount())
                    .build();
        }
    }
}
