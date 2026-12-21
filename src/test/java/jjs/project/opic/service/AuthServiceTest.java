package jjs.project.opic.service;

import io.jsonwebtoken.JwtException;
import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.dto.AuthDto;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.support.TestLogin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 재발급, 로그아웃 (DB의 refresh_token과 비교)
@SpringBootTest
class AuthServiceTest {

    @Autowired AuthService authService;
    @Autowired UserService userService;
    @Autowired UserRepository userRepository;
    @Autowired TokenProvider tokenProvider;
    @MockitoBean GeminiService geminiService;

    @AfterEach
    void tearDown() {
        TestLogin.logout();
    }

    @Test
    void 저장된_Refresh_Token이면_Access_Token을_다시_준다() {
        User user = TestLogin.newUser(userRepository);
        AuthDto.TokenResponse login = loginTokens(user);

        AuthDto.TokenResponse reissued = authService.reissue(new AuthDto.ReissueRequest(login.getAccessToken(), login.getRefreshToken()));

        assertThat(tokenProvider.getAuthentication(reissued.getAccessToken()).getName()).isEqualTo(String.valueOf(user.getId()));
        assertThat(reissued.getRefreshToken()).isEqualTo(login.getRefreshToken());
    }

    @Test
    void 저장된_것과_다른_Refresh_Token이면_거절() {
        User user = TestLogin.newUser(userRepository);
        AuthDto.TokenResponse login = loginTokens(user);
        String otherRefresh = tokenProvider.generateRefreshToken();

        assertThatThrownBy(() -> authService.reissue(new AuthDto.ReissueRequest(login.getAccessToken(), otherRefresh)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void 로그아웃하면_재발급이_안_된다() {
        User user = TestLogin.newUser(userRepository);
        AuthDto.TokenResponse login = loginTokens(user);

        TestLogin.loginAs(user);
        authService.logout();

        assertThat(userRepository.findById(user.getId()).orElseThrow().getRefreshToken()).isNull();
        assertThatThrownBy(() -> authService.reissue(new AuthDto.ReissueRequest(login.getAccessToken(), login.getRefreshToken())))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void 내_정보_조회() {
        User user = TestLogin.loginAsNewUser(userRepository);

        assertThat(userService.getMyInfo().getUserId()).isEqualTo(user.getId());
        assertThat(userService.getMyInfo().getNickname()).isEqualTo("tester");
    }

    // OAuth2LoginSuccessHandler가 하는 일: 토큰 발급 + Refresh Token 저장
    private AuthDto.TokenResponse loginTokens(User user) {
        AuthDto.TokenResponse tokens = tokenProvider.generateTokenDto(user.getId(), Role.ROLE_USER);
        authService.updateRefreshToken(user.getId(), tokens.getRefreshToken());
        return tokens;
    }
}
