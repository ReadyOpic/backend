package jjs.project.opic.dto;

import jjs.project.opic.domain.User;
import lombok.Getter;

/** 로그인한 사용자 정보 (화면 위쪽 이름, 사진) */
@Getter
public class UserResponse {

    private final Long userId;
    private final String nickname;
    private final String email;
    private final String imageUrl;

    public UserResponse(User user) {
        this.userId = user.getId();
        this.nickname = user.getNickname();
        this.email = user.getEmail();
        this.imageUrl = user.getImageUrl();
    }
}
