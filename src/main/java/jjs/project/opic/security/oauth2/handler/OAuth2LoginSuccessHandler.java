package jjs.project.opic.security.oauth2.handler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jjs.project.opic.dto.AuthDto;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.security.oauth2.CustomOAuth2User;
import jjs.project.opic.service.AuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

// 소셜 로그인 성공: JWT를 발급하고 프론트엔드 /login/callback으로 보낸다.
// 토큰은 URL의 # 뒤(fragment)에 붙인다. fragment는 서버로 전송되지 않아 서버 로그나 Referer에 남지 않는다.
@Slf4j
@Component
public class OAuth2LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final AuthService authService;
    private final TokenProvider tokenProvider;
    private final String frontendUrl;

    public OAuth2LoginSuccessHandler(AuthService authService,
                                     TokenProvider tokenProvider,
                                     @Value("${app.frontend-url}") String frontendUrl) {
        this.authService = authService;
        this.tokenProvider = tokenProvider;
        this.frontendUrl = frontendUrl;
    }


    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException {
        CustomOAuth2User oAuth2User = (CustomOAuth2User) authentication.getPrincipal();
        Long userId = oAuth2User.getUserId();
        log.info("OAuth2 로그인 성공: userId={}", userId);

        AuthDto.TokenResponse tokenResponse = tokenProvider.generateTokenDto(userId, oAuth2User.getRole());
        authService.updateRefreshToken(userId, tokenResponse.getRefreshToken());  // 로그인할 때마다 Refresh Token 교체

        clearAuthenticationAttributes(request);
        getRedirectStrategy().sendRedirect(request, response, makeRedirectUrl(tokenResponse));
    }

    private String makeRedirectUrl(AuthDto.TokenResponse tokenResponse) {
        String fragment = UriComponentsBuilder.newInstance()
                .queryParam("grantType", tokenResponse.getGrantType())
                .queryParam("accessToken", tokenResponse.getAccessToken())
                .queryParam("accessTokenExpiresIn", tokenResponse.getAccessTokenExpiresIn())
                .queryParam("refreshToken", tokenResponse.getRefreshToken())
                .build().encode().getQuery();
        return frontendUrl + "/login/callback#" + fragment;
    }
}
