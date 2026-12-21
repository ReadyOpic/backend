package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class AuthDto {

    // ======== < Request DTO > ======== //

    // Access Token 재발급 요청 body: 만료된 Access Token + Refresh Token
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class ReissueRequest {

        private String accessToken;
        private String refreshToken;

        public ReissueRequest(String accessToken, String refreshToken) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }
    }


    // ======== < Response DTO > ======== //

    // JWT 발급/재발급 결과
    @Getter
    public static class TokenResponse {

        private final String grantType;
        private final String accessToken;
        private final Long accessTokenExpiresIn;
        private final String refreshToken;

        @Builder
        public TokenResponse(String grantType, String accessToken, Long accessTokenExpiresIn, String refreshToken) {
            this.grantType = grantType;
            this.accessToken = accessToken;
            this.accessTokenExpiresIn = accessTokenExpiresIn;
            this.refreshToken = refreshToken;
        }
    }
}
