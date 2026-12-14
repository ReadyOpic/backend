package jjs.project.opic.response;

import lombok.Builder;
import lombok.Getter;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 모든 API 응답을 감싸는 공통 응답 객체: { status, message, code, timestamp, data } */
@Getter
public class ResponseData<T> {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy. M. d. a h:mm").withLocale(Locale.forLanguageTag("ko"));

    private final int status;
    private final String message;
    private final ResponseCode code;
    private final String timestamp;
    private final T data;

    @Builder
    private ResponseData(int status, String message, ResponseCode code, String timestamp, T data) {
        this.status = status;
        this.message = message;
        this.code = code;
        this.timestamp = timestamp;
        this.data = data;
    }

    // response data가 없을때
    public static ResponseEntity<ResponseData<Void>> toResponseEntity(ResponseCode responseCode) {
        return toResponseEntity(responseCode, null);
    }

    // response data가 있을때
    public static <T> ResponseEntity<ResponseData<T>> toResponseEntity(ResponseCode responseCode, T data) {
        return build(responseCode, responseCode.getMessage(), data);
    }

    // 실패 응답: 화면에 보여줄 구체적인 오류 메시지를 message에 담는다
    public static ResponseEntity<ResponseData<Void>> toErrorResponseEntity(ResponseCode responseCode, String message) {
        return build(responseCode, message != null ? message : responseCode.getMessage(), null);
    }

    private static <T> ResponseEntity<ResponseData<T>> build(ResponseCode responseCode, String message, T data) {
        return ResponseEntity
                .status(responseCode.getHttpStatus())
                .body(ResponseData.<T>builder()
                        .status(responseCode.getHttpStatus())
                        .message(message)
                        .code(responseCode)
                        .timestamp(LocalDateTime.now().format(TIMESTAMP_FORMAT))
                        .data(data)
                        .build());
    }
}
