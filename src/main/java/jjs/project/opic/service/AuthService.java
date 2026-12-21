package jjs.project.opic.service;

import jjs.project.opic.dto.AuthDto;

public interface AuthService {

    AuthDto.TokenResponse reissue(AuthDto.ReissueRequest reissueRequest);

    void logout();

    void updateRefreshToken(Long userId, String refreshToken);
}
