package jjs.project.opic.controller;

import jjs.project.opic.dto.ReissueRequest;
import jjs.project.opic.dto.TokenResponse;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import jjs.project.opic.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 자체는 Spring Security가 처리한다: 프론트가 /oauth2/authorization/google로 이동 → 구글 로그인 →
 * /login/oauth2/code/google → OAuth2LoginSuccessHandler가 JWT를 들고 프론트 /login/callback으로 보낸다.
 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;


    /** 로그인 유지: Access Token 재발급 [JWT X] */
    @PostMapping("/reissue")
    public ResponseEntity<ResponseData<TokenResponse>> reissue(@RequestBody ReissueRequest reissueRequest) {
        TokenResponse tokenResponse = authService.reissue(reissueRequest);
        return ResponseData.toResponseEntity(ResponseCode.REISSUE_SUCCESS, tokenResponse);
    }

    /** 로그아웃 [JWT O] */
    @PostMapping("/logout")
    public ResponseEntity<ResponseData<Void>> logout() {
        authService.logout();
        return ResponseData.toResponseEntity(ResponseCode.LOGOUT_SUCCESS);
    }
}
