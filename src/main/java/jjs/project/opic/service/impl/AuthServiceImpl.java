package jjs.project.opic.service.impl;

import io.jsonwebtoken.JwtException;
import jjs.project.opic.domain.User;
import jjs.project.opic.dto.AuthDto;
import jjs.project.opic.security.jwt.TokenProvider;
import jjs.project.opic.service.AuthService;
import jjs.project.opic.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserService userService;
    private final TokenProvider tokenProvider;


    // Access Token 재발급 (만료된 Access Token + Refresh Token으로)
    @Transactional(readOnly = true)
    @Override
    public AuthDto.TokenResponse reissue(AuthDto.ReissueRequest reissueRequest) {
        String accessToken = reissueRequest.getAccessToken();
        String refreshToken = reissueRequest.getRefreshToken();
        if (!StringUtils.hasText(accessToken) || !StringUtils.hasText(refreshToken)) {
            throw new JwtException("accessToken과 refreshToken이 모두 필요합니다.");
        }

        // Refresh Token 유효성 검사
        if (!tokenProvider.validateToken(refreshToken)) {
            throw new JwtException("Refresh Token이 잘못되었거나 만료되었습니다. 다시 로그인해 주세요.");
        }

        // Access Token에서 userId 꺼내기 (만료됐어도 서명만 맞으면 읽을 수 있음)
        Authentication authentication = tokenProvider.getAuthentication(accessToken);
        Long userId = Long.valueOf(authentication.getName());
        User user = userService.findUser(userId);

        // DB의 Refresh Token과 같은지 검사 (로그아웃했거나 다른 곳에서 다시 로그인했으면 다름)
        if (!refreshToken.equals(user.getRefreshToken())) {
            throw new JwtException("Refresh Token이 일치하지 않습니다. 다시 로그인해 주세요.");
        }

        return tokenProvider.generateAccessTokenByRefreshToken(userId, user.getRole(), refreshToken);
    }

    // 로그아웃: DB의 Refresh Token을 지워 재발급을 막음 (Access Token은 프론트에서 지움)
    @Transactional
    @Override
    public void logout() {
        User user = userService.findLoginUser();
        user.updateRefreshToken(null);
    }

    // 로그인 성공 시 Refresh Token 저장 (있으면 교체)
    @Transactional
    @Override
    public void updateRefreshToken(Long userId, String refreshToken) {
        User user = userService.findUser(userId);
        user.updateRefreshToken(refreshToken);
    }
}
