package jjs.project.opic.security.oauth2;

import jjs.project.opic.domain.enums.Role;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.util.Collection;
import java.util.Map;

/** 소셜 로그인 결과에 우리 서비스의 userId, 권한을 덧붙인 사용자 객체 */
@Getter
public class CustomOAuth2User extends DefaultOAuth2User {

    private final Long userId;
    private final Role role;

    public CustomOAuth2User(Collection<? extends GrantedAuthority> authorities,
                            Map<String, Object> attributes,
                            String nameAttributeKey,
                            Long userId,
                            Role role) {
        super(authorities, attributes, nameAttributeKey);
        this.userId = userId;
        this.role = role;
    }
}
