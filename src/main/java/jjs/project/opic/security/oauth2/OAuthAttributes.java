package jjs.project.opic.security.oauth2;

import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.domain.enums.SocialType;
import jjs.project.opic.security.oauth2.userinfo.GoogleOAuth2UserInfo;
import jjs.project.opic.security.oauth2.userinfo.OAuth2UserInfo;
import lombok.Getter;

import java.util.Map;

/** 소셜 종류별로 사용자 정보를 나눠 담는다. 제공자를 늘리면 of()에 분기를 추가한다. */
@Getter
public class OAuthAttributes {

    private final String nameAttributeKey;  // 소셜 제공자가 정한 사용자 식별 키 이름 (구글: sub)
    private final OAuth2UserInfo oauth2UserInfo;

    public OAuthAttributes(String nameAttributeKey, OAuth2UserInfo oauth2UserInfo) {
        this.nameAttributeKey = nameAttributeKey;
        this.oauth2UserInfo = oauth2UserInfo;
    }


    public static OAuthAttributes of(SocialType socialType, String userNameAttributeName, Map<String, Object> attributes) {
        return switch (socialType) {
            case GOOGLE -> new OAuthAttributes(userNameAttributeName, new GoogleOAuth2UserInfo(attributes));
        };
    }

    public User toEntity(SocialType socialType) {
        return User.UserSaveBuilder()
                .email(oauth2UserInfo.getEmail())
                .nickname(oauth2UserInfo.getNickname())
                .imageUrl(oauth2UserInfo.getImageUrl())
                .socialType(socialType)
                .socialId(oauth2UserInfo.getId())
                .role(Role.ROLE_USER)
                .build();
    }
}
