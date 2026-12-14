package jjs.project.opic.security.oauth2;

import jjs.project.opic.domain.User;
import jjs.project.opic.domain.enums.SocialType;
import jjs.project.opic.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Map;

/** 소셜 로그인 성공 직후: 제공자에게 받은 사용자 정보로 회원을 찾거나 새로 만든다. */
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    private final UserRepository userRepository;
    private final OAuth2UserService<OAuth2UserRequest, OAuth2User> delegate = new DefaultOAuth2UserService();


    @Transactional
    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = delegate.loadUser(userRequest);

        String registrationId = userRequest.getClientRegistration().getRegistrationId();  // '/oauth2/authorization/google'의 'google'
        SocialType socialType = getSocialType(registrationId);

        String userNameAttributeName = userRequest.getClientRegistration()
                .getProviderDetails().getUserInfoEndpoint().getUserNameAttributeName();
        Map<String, Object> attributes = oAuth2User.getAttributes();

        OAuthAttributes extractAttributes = OAuthAttributes.of(socialType, userNameAttributeName, attributes);
        User user = saveOrUpdate(extractAttributes, socialType);

        return new CustomOAuth2User(
                Collections.singleton(new SimpleGrantedAuthority(user.getRole().name())),
                attributes,
                extractAttributes.getNameAttributeKey(),
                user.getId(),
                user.getRole()
        );
    }

    private SocialType getSocialType(String registrationId) {
        if ("google".equals(registrationId)) {
            return SocialType.GOOGLE;
        }
        throw new OAuth2AuthenticationException(new OAuth2Error("unsupported_provider"), "지원하지 않는 로그인 방식입니다: " + registrationId);
    }

    private User saveOrUpdate(OAuthAttributes attributes, SocialType socialType) {
        String socialId = attributes.getOauth2UserInfo().getId();
        return userRepository.findBySocialTypeAndSocialId(socialType, socialId)
                .map(user -> {
                    user.updateProfile(attributes.getOauth2UserInfo().getEmail(),
                            attributes.getOauth2UserInfo().getNickname(),
                            attributes.getOauth2UserInfo().getImageUrl());
                    return user;
                })
                .orElseGet(() -> userRepository.save(attributes.toEntity(socialType)));
    }
}
