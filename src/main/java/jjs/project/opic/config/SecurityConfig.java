package jjs.project.opic.config;

import jjs.project.opic.security.jwt.JwtFilter;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.security.jwt.handler.JwtAccessDeniedHandler;
import jjs.project.opic.security.jwt.handler.JwtAuthenticationEntryPoint;
import jjs.project.opic.security.jwt.handler.JwtExceptionFilter;
import jjs.project.opic.security.jwt.handler.SecurityErrorWriter;
import jjs.project.opic.security.oauth2.CustomOAuth2UserService;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginFailureHandler;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginSuccessHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@RequiredArgsConstructor
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final TokenProvider tokenProvider;
    private final SecurityErrorWriter securityErrorWriter;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
    private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler;


    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .httpBasic(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)  // JWT를 헤더로 보내고 쿠키 인증을 쓰지 않으므로 CSRF 토큰이 필요 없다.
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)  // 로그아웃은 AuthController의 POST /logout이 처리한다.
                .sessionManagement(sessionManagement -> sessionManagement
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(Customizer.withDefaults())  // CorsConfig의 corsConfigurationSource Bean

                .authorizeHttpRequests(authorizeRequests -> authorizeRequests
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error", "/favicon.ico").permitAll()
                        .requestMatchers("/oauth2/**", "/login/oauth2/**", "/reissue").permitAll()
                        // 시험, 기록, 듣기, 사용자 API는 모두 로그인 필요 (Gemini 비용이 드는 API를 아무나 못 부르게)
                        .anyRequest().hasAnyAuthority("ROLE_USER", "ROLE_ADMIN"))

                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler))

                .oauth2Login(oauth2 -> oauth2
                        .successHandler(oAuth2LoginSuccessHandler)
                        .failureHandler(oAuth2LoginFailureHandler)
                        .userInfoEndpoint(userInfo -> userInfo.userService(customOAuth2UserService)))

                .addFilterBefore(new JwtFilter(tokenProvider), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtExceptionFilter(securityErrorWriter), JwtFilter.class);

        return http.build();
    }
}
