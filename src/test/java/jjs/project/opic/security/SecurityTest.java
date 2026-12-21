package jjs.project.opic.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jjs.project.opic.controller.AuthController;
import jjs.project.opic.controller.ExamController;
import jjs.project.opic.controller.HistoryController;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.dto.AuthDto;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.security.oauth2.CustomOAuth2UserService;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginFailureHandler;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginSuccessHandler;
import jjs.project.opic.service.AuthService;
import jjs.project.opic.service.ExamService;
import jjs.project.opic.service.HistoryService;
import jjs.project.opic.support.SecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 실제 SecurityConfig + JwtFilter로 로그인 여부에 따른 응답을 확인한다.
@WebMvcTest({ExamController.class, HistoryController.class, AuthController.class})
@MockitoBean(types = {JpaMetamodelMappingContext.class,
        CustomOAuth2UserService.class, OAuth2LoginSuccessHandler.class, OAuth2LoginFailureHandler.class})
@Import(SecurityTestConfig.class)
class SecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired TokenProvider tokenProvider;
    @MockitoBean ExamService examService;
    @MockitoBean HistoryService historyService;
    @MockitoBean AuthService authService;

    @Value("${jwt.secret}") String secret;

    @Test
    void 토큰_없이_시험을_시작하면_401이고_Gemini를_부르지_않는다() throws Exception {
        mockMvc.perform(post("/exams"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
        verifyNoInteractions(examService);
    }

    @Test
    void 토큰_없이_기록과_듣기도_401() throws Exception {
        mockMvc.perform(get("/history")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/history/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/audio/1")).andExpect(status().isUnauthorized());
        verifyNoInteractions(historyService);
    }

    @Test
    void 올바른_토큰이면_통과() throws Exception {
        when(historyService.getHistory()).thenReturn(List.of());
        String token = tokenProvider.generateAccessToken(1L, Role.ROLE_USER);

        mockMvc.perform(get("/history").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_HISTORY"));
    }

    @Test
    void 만료된_토큰이면_TOKEN_EXPIRED() throws Exception {
        String expired = Jwts.builder()
                .subject("1")
                .claim("auth", "ROLE_USER")
                .expiration(new Date(System.currentTimeMillis() - 1000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)), Jwts.SIG.HS512)
                .compact();

        mockMvc.perform(get("/history").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void 서명이_틀리거나_깨진_토큰이면_TOKEN_ERROR() throws Exception {
        String otherKeyToken = Jwts.builder()
                .subject("1")
                .claim("auth", "ROLE_USER")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Jwts.SIG.HS512.key().build())
                .compact();

        mockMvc.perform(get("/history").header("Authorization", "Bearer " + otherKeyToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_ERROR"));
        mockMvc.perform(get("/history").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_ERROR"));
    }

    @Test
    void 재발급은_로그인_없이_부를_수_있다() throws Exception {
        when(authService.reissue(any())).thenReturn(new AuthDto.TokenResponse("bearer", "new-access", 123L, "refresh"));

        mockMvc.perform(post("/reissue")
                        .header("Authorization", "Bearer expired-or-broken") // 만료 토큰이 붙어 와도 막지 않는다
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessToken\":\"a\",\"refreshToken\":\"r\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("REISSUE_SUCCESS"))
                .andExpect(jsonPath("$.data.accessToken").value("new-access"));
    }

    @Test
    void 로그아웃은_로그인이_필요하다() throws Exception {
        mockMvc.perform(post("/logout")).andExpect(status().isUnauthorized());

        String token = tokenProvider.generateAccessToken(1L, Role.ROLE_USER);
        mockMvc.perform(post("/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("LOGOUT_SUCCESS"));
    }

    @Test
    void 구글_로그인_시작은_구글로_보낸다() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("https://accounts.google.com/")));
    }

    @Test
    void 프론트_주소의_CORS_사전요청은_허용() throws Exception {
        mockMvc.perform(options("/exams")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void 로그인_성공_토큰은_userId와_권한을_담는다() {
        AuthDto.TokenResponse tokens = tokenProvider.generateTokenDto(42L, Role.ROLE_USER);

        org.assertj.core.api.Assertions.assertThat(tokenProvider.getAuthentication(tokens.getAccessToken()).getName()).isEqualTo("42");
        org.assertj.core.api.Assertions.assertThat(tokenProvider.validateToken(tokens.getRefreshToken())).isTrue();
        org.assertj.core.api.Assertions.assertThat(tokens.getGrantType()).isEqualTo("bearer");
    }
}
