package jjs.project.opic.util;

import jjs.project.opic.exception.UnauthorizedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public class SecurityUtil {

    private SecurityUtil() {
    }

    /** 현재 로그인한 사용자의 PK(userId)를 JWT 인증 정보에서 꺼낸다. */
    public static Long getCurrentMemberId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        try {
            return Long.parseLong(authentication.getName());
        } catch (NumberFormatException e) {
            throw new UnauthorizedException("로그인 정보가 올바르지 않습니다.");
        }
    }
}
