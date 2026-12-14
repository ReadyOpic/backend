package jjs.project.opic.security.jwt.handler;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jjs.project.opic.response.ResponseCode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** JwtFilter에서 난 JWT 예외를 401 ResponseData로 바꾼다. (만료: TOKEN_EXPIRED, 그 밖: TOKEN_ERROR) */
@RequiredArgsConstructor
public class JwtExceptionFilter extends OncePerRequestFilter {

    private final SecurityErrorWriter securityErrorWriter;


    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } catch (ExpiredJwtException e) {
            securityErrorWriter.write(response, ResponseCode.TOKEN_EXPIRED);
        } catch (JwtException e) {
            securityErrorWriter.write(response, ResponseCode.TOKEN_ERROR);
        }
    }
}
