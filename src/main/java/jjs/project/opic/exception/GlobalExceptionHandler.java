package jjs.project.opic.exception;

import io.jsonwebtoken.JwtException;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** 모든 오류 응답도 ResponseData 형태로 감싼다. message에는 화면에 보여줄 구체적인 오류 내용이 들어간다. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ResponseData<Void>> handleNotFoundException(NotFoundException ex) {
        return logAndResponse(ResponseCode.NOT_FOUND, ex.getMessage(), null);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ResponseData<Void>> handleBadRequestException(BadRequestException ex) {
        return logAndResponse(ResponseCode.BAD_REQUEST, ex.getMessage(), null);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ResponseData<Void>> handleUnauthorizedException(UnauthorizedException ex) {
        return logAndResponse(ResponseCode.UNAUTHORIZED, ex.getMessage(), null);
    }

    /** 재발급(/reissue) 중 토큰이 잘못된 경우 */
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ResponseData<Void>> handleJwtException(JwtException ex) {
        return logAndResponse(ResponseCode.TOKEN_ERROR, ex.getMessage(), null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ResponseData<Void>> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex) {
        return logAndResponse(ResponseCode.CONTENT_TOO_LARGE, "녹음 파일이 너무 큽니다.", null);
    }

    @ExceptionHandler(GeminiException.class)
    public ResponseEntity<ResponseData<Void>> handleGeminiException(GeminiException ex) {
        return logAndResponse(ResponseCode.GEMINI_ERROR, ex.getMessage(), ex);
    }

    /** 요청 body(JSON)를 읽지 못한 경우 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ResponseData<Void>> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        return logAndResponse(ResponseCode.BAD_REQUEST, "요청 본문을 읽을 수 없습니다.", null);
    }

    /** 경로나 파라미터의 값 형식이 틀린 경우 (예: /api/history/abc) */
    @ExceptionHandler(TypeMismatchException.class)
    public ResponseEntity<ResponseData<Void>> handleTypeMismatchException(TypeMismatchException ex) {
        return logAndResponse(ResponseCode.BAD_REQUEST, "요청 값의 형식이 올바르지 않습니다.", null);
    }

    /** 그 밖의 예외: Spring이 정한 4xx(파라미터 누락, 잘못된 JSON 등)는 400/404로, 나머지는 500으로 응답한다. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseData<Void>> handleException(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            ResponseCode responseCode = errorResponse.getStatusCode().value() == 404
                    ? ResponseCode.NOT_FOUND : ResponseCode.BAD_REQUEST;
            return logAndResponse(responseCode, responseCode.getMessage(), null);
        }
        return logAndResponse(ResponseCode.INTERNAL_SERVER_ERROR, ResponseCode.INTERNAL_SERVER_ERROR.getMessage(), ex);
    }

    // ========== 유틸성 메소드 ========== //

    private ResponseEntity<ResponseData<Void>> logAndResponse(ResponseCode responseCode, String message, Exception ex) {
        if (ex != null) {
            log.error("{} {}", responseCode.getHttpStatus(), message, ex);
        } else {
            log.warn("{} {}", responseCode.getHttpStatus(), message);
        }
        return ResponseData.toErrorResponseEntity(responseCode, message);
    }
}
