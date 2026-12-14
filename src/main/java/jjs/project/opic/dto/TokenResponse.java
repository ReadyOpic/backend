package jjs.project.opic.dto;

import lombok.Builder;
import lombok.Getter;

/** JWT 발급/재발급 결과 */
@Getter
public class TokenResponse {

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
