package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Access Token 재발급 요청 body: 만료된 Access Token + Refresh Token */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class ReissueRequest {

    private String accessToken;
    private String refreshToken;

    public ReissueRequest(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }
}
