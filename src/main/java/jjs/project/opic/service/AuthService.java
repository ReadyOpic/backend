package jjs.project.opic.service;

import jjs.project.opic.dto.ReissueRequest;
import jjs.project.opic.dto.TokenResponse;

public interface AuthService {

    TokenResponse reissue(ReissueRequest reissueRequest);

    void logout();

    void updateRefreshToken(Long userId, String refreshToken);
}
