package jjs.project.opic.support;

import jjs.project.opic.config.CorsConfig;
import jjs.project.opic.config.SecurityConfig;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.security.jwt.handler.JwtAccessDeniedHandler;
import jjs.project.opic.security.jwt.handler.JwtAuthenticationEntryPoint;
import jjs.project.opic.security.jwt.handler.SecurityErrorWriter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/**
 * @WebMvcTest는 SecurityConfig를 자동으로 읽지 않는다. 실제 필터 체인(JWT 검사, 401 응답)을 그대로 쓰려고 불러온다.
 * OAuth2 로그인 쪽 Bean(CustomOAuth2UserService, 성공/실패 핸들러)은 각 테스트에서 @MockitoBean으로 채운다.
 */
@TestConfiguration
@Import({SecurityConfig.class, CorsConfig.class, TokenProvider.class, SecurityErrorWriter.class,
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class})
public class SecurityTestConfig {
}
