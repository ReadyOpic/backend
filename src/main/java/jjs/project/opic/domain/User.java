package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.enums.Role;
import jjs.project.opic.domain.enums.SocialType;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 소셜 로그인한 사용자.
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_social", columnNames = {"social_type", "social_id"})
})
@Entity
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    private String email;

    private String nickname;

    private static final int IMAGE_URL_MAX_LENGTH = 500;

    @Column(name = "image_url", length = IMAGE_URL_MAX_LENGTH)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "social_type", nullable = false, length = 20)
    private SocialType socialType;

    // 소셜 제공자가 주는 고유 id (구글은 sub)
    @Column(name = "social_id", nullable = false)
    private String socialId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "refresh_token", length = 500)
    private String refreshToken;


    @Builder(builderClassName = "UserSaveBuilder", builderMethodName = "UserSaveBuilder")
    public User(String email, String nickname, String imageUrl, SocialType socialType, String socialId, Role role) {
        // 처음 소셜 로그인할 때만 쓰는 빌더 (refreshToken은 로그인 성공 후 따로 저장한다)
        this.email = email;
        this.nickname = nickname;
        this.imageUrl = shortEnough(imageUrl);
        this.socialType = socialType;
        this.socialId = socialId;
        this.role = role;
    }


    // 다시 로그인할 때 바뀐 프로필(이름, 사진, 이메일)을 반영
    public void updateProfile(String email, String nickname, String imageUrl) {
        this.email = email;
        this.nickname = nickname;
        this.imageUrl = shortEnough(imageUrl);
    }

    public void updateRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    // 사진 주소가 컬럼보다 길면 저장이 실패해 로그인이 막힌다. 자르면 깨진 주소가 되므로 사진 없이 저장한다.
    private static String shortEnough(String imageUrl) {
        return imageUrl != null && imageUrl.length() > IMAGE_URL_MAX_LENGTH ? null : imageUrl;
    }
}
