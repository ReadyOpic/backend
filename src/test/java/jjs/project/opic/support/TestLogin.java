package jjs.project.opic.support;

import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.domain.enums.SocialType;
import jjs.project.opic.repository.UserRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

/** 서비스 테스트용: 새 회원을 만들고 JwtFilter가 하는 것처럼 SecurityContext에 로그인 정보를 넣는다. */
public class TestLogin {

    private TestLogin() {
    }

    public static User newUser(UserRepository userRepository) {
        return userRepository.save(User.UserSaveBuilder()
                .email("tester@example.com")
                .nickname("tester")
                .socialType(SocialType.GOOGLE)
                .socialId(UUID.randomUUID().toString())
                .role(Role.ROLE_USER)
                .build());
    }

    public static void loginAs(User user) {
        var authorities = List.of(new SimpleGrantedAuthority(user.getRole().name()));
        var principal = new org.springframework.security.core.userdetails.User(String.valueOf(user.getId()), "", authorities);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "", authorities));
    }

    public static User loginAsNewUser(UserRepository userRepository) {
        User user = newUser(userRepository);
        loginAs(user);
        return user;
    }

    public static void logout() {
        SecurityContextHolder.clearContext();
    }
}
