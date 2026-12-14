package jjs.project.opic.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.dto.TokenResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

/** JWT 발급, 검증, 인증 객체 생성 */
@Slf4j
@Component
public class TokenProvider {

    private static final String AUTHORITIES_KEY = "auth";
    private static final String BEARER_TYPE = "bearer";
    private static final long ACCESS_TOKEN_EXPIRE_TIME = 1000L * 60 * 120;           // 2시간
    private static final long REFRESH_TOKEN_EXPIRE_TIME = 1000L * 60 * 60 * 24 * 14; // 2주

    private final SecretKey key;

    public TokenProvider(@Value("${jwt.secret}") String secretKey) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("jwt.secret이 비어 있습니다. secrets.properties에 jwt.secret을 넣어 주세요. (README의 로그인 설정 참고)");
        }
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
    }


    /** 로그인 성공: Access + Refresh 토큰을 새로 만든다. */
    public TokenResponse generateTokenDto(Long userId, Role role) {
        String accessToken = generateAccessToken(userId, role);
        return toTokenResponse(accessToken, generateRefreshToken());
    }

    /** 재발급: Access 토큰만 새로 만들고 Refresh 토큰은 그대로 돌려준다. */
    public TokenResponse generateAccessTokenByRefreshToken(Long userId, Role role, String refreshToken) {
        String accessToken = generateAccessToken(userId, role);
        return toTokenResponse(accessToken, refreshToken);
    }

    public String generateAccessToken(Long userId, Role role) {
        Date expiresIn = new Date(System.currentTimeMillis() + ACCESS_TOKEN_EXPIRE_TIME);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(AUTHORITIES_KEY, role.name())
                .expiration(expiresIn)
                .signWith(key, Jwts.SIG.HS512)
                .compact();
    }

    /**
     * Refresh 토큰에는 만료 시간과 랜덤 id만 담는다. 누구의 토큰인지는 DB(users.refresh_token)와 비교해서 확인한다.
     * 랜덤 id(jti)가 없으면 같은 초에 만든 토큰끼리 문자열이 똑같아져 서로 구별되지 않는다.
     */
    public String generateRefreshToken() {
        Date expiresIn = new Date(System.currentTimeMillis() + REFRESH_TOKEN_EXPIRE_TIME);
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .expiration(expiresIn)
                .signWith(key, Jwts.SIG.HS512)
                .compact();
    }

    /** Access 토큰의 userId와 권한으로 Spring Security 인증 객체를 만든다. (만료된 토큰도 서명이 맞으면 읽는다: 재발급용) */
    public Authentication getAuthentication(String accessToken) {
        Claims claims = parseClaims(accessToken);

        if (claims.get(AUTHORITIES_KEY) == null || claims.getSubject() == null) {
            throw new JwtException("권한 정보가 없는 토큰입니다.");
        }

        Collection<? extends GrantedAuthority> authorities =
                Arrays.stream(claims.get(AUTHORITIES_KEY).toString().split(","))
                        .map(SimpleGrantedAuthority::new)
                        .toList();

        UserDetails principal = new User(claims.getSubject(), "", authorities);
        return new UsernamePasswordAuthenticationToken(principal, "", authorities);
    }

    /** 서명이 맞고 만료되지 않은 토큰인지 */
    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (ExpiredJwtException e) {
            log.info("만료된 JWT 토큰입니다.");
        } catch (JwtException | IllegalArgumentException e) {
            log.info("잘못된 JWT 토큰입니다: {}", e.getMessage());
        }
        return false;
    }

    /** 서명은 맞는데 만료된 토큰이면 true. 서명이 틀리면 JwtException이 그대로 나간다. */
    public boolean isExpiredToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return false;
        } catch (ExpiredJwtException e) {
            return true;
        }
    }

    // ========== 유틸성 메소드 ========== //

    private Claims parseClaims(String token) {
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (ExpiredJwtException e) {
            return e.getClaims();
        }
    }

    private TokenResponse toTokenResponse(String accessToken, String refreshToken) {
        return TokenResponse.builder()
                .grantType(BEARER_TYPE)
                .accessToken(accessToken)
                .accessTokenExpiresIn(parseClaims(accessToken).getExpiration().getTime())
                .refreshToken(refreshToken)
                .build();
    }
}
