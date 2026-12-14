package jjs.project.opic.security.oauth2.userinfo;

import java.util.Map;

/** 소셜 제공자마다 다른 사용자 정보 JSON에서 필요한 값만 꺼낸다. */
public abstract class OAuth2UserInfo {

    protected Map<String, Object> attributes;

    public OAuth2UserInfo(Map<String, Object> attributes) {
        this.attributes = attributes;
    }

    public abstract String getId();  // 소셜 식별 값 (구글: sub)
    public abstract String getEmail();
    public abstract String getNickname();
    public abstract String getImageUrl();
}
