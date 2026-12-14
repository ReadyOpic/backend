package jjs.project.opic.exception;

/** 로그인 정보가 없거나 토큰이 잘못된 경우 (401) */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
