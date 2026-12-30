package jjs.project.opic.response;

import jjs.project.opic.response.responseitem.MessageItem;
import jjs.project.opic.response.responseitem.StatusItem;
import lombok.Getter;

@Getter
public enum ResponseCode {

    // Exam 성공 응답
    CREATED_EXAM(StatusItem.CREATED, MessageItem.CREATED_EXAM),
    ACCEPTED_ANSWER(StatusItem.ACCEPTED, MessageItem.ACCEPTED_ANSWER),
    COMPLETE_EXAM(StatusItem.OK, MessageItem.COMPLETE_EXAM),
    READ_FEEDBACK(StatusItem.OK, MessageItem.READ_FEEDBACK),
    READ_ANSWER_FEEDBACK(StatusItem.OK, MessageItem.READ_ANSWER_FEEDBACK),
    READ_UNFINISHED_EXAM(StatusItem.OK, MessageItem.READ_UNFINISHED_EXAM),
    READ_TOPICS(StatusItem.OK, MessageItem.READ_TOPICS),
    DELETE_UNFINISHED_EXAM(StatusItem.OK, MessageItem.DELETE_UNFINISHED_EXAM),

    // History 성공 응답
    READ_HISTORY(StatusItem.OK, MessageItem.READ_HISTORY),
    READ_EXAM(StatusItem.OK, MessageItem.READ_EXAM),

    // MistakeNote 성공 응답
    READ_MISTAKE_NOTES(StatusItem.OK, MessageItem.READ_MISTAKE_NOTES),
    REVIEW_MISTAKE_NOTE(StatusItem.OK, MessageItem.REVIEW_MISTAKE_NOTE),
    MEMORIZE_MISTAKE_NOTE(StatusItem.OK, MessageItem.MEMORIZE_MISTAKE_NOTE),

    // Sentence 성공 응답
    CREATED_SENTENCES(StatusItem.CREATED, MessageItem.CREATED_SENTENCES),
    READ_SENTENCE_FEEDBACK(StatusItem.OK, MessageItem.READ_SENTENCE_FEEDBACK),
    READ_SENTENCE_PRACTICES(StatusItem.OK, MessageItem.READ_SENTENCE_PRACTICES),
    READ_SENTENCE_PRACTICE(StatusItem.OK, MessageItem.READ_SENTENCE_PRACTICE),

    // Auth / User 성공 응답
    REISSUE_SUCCESS(StatusItem.OK, MessageItem.REISSUE_SUCCESS),
    LOGOUT_SUCCESS(StatusItem.OK, MessageItem.LOGOUT_SUCCESS),
    READ_USER(StatusItem.OK, MessageItem.READ_USER),

    // 실패 응답
    BAD_REQUEST(StatusItem.BAD_REQUEST, MessageItem.BAD_REQUEST),
    UNAUTHORIZED(StatusItem.UNAUTHORIZED, MessageItem.UNAUTHORIZED),
    TOKEN_ERROR(StatusItem.UNAUTHORIZED, MessageItem.TOKEN_ERROR),
    TOKEN_EXPIRED(StatusItem.UNAUTHORIZED, MessageItem.TOKEN_EXPIRED),
    FORBIDDEN(StatusItem.FORBIDDEN, MessageItem.FORBIDDEN),
    NOT_FOUND(StatusItem.NOT_FOUND, MessageItem.NOT_FOUND),
    CONTENT_TOO_LARGE(StatusItem.CONTENT_TOO_LARGE, MessageItem.CONTENT_TOO_LARGE),
    GEMINI_ERROR(StatusItem.BAD_GATEWAY, MessageItem.GEMINI_ERROR),
    INTERNAL_SERVER_ERROR(StatusItem.INTERNAL_SERVER_ERROR, MessageItem.INTERNAL_SERVER_ERROR);

    private final int httpStatus;
    private final String message;

    ResponseCode(int httpStatus, String message) {
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
