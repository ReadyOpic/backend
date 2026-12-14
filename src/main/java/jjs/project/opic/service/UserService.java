package jjs.project.opic.service;

import jjs.project.opic.domain.User;
import jjs.project.opic.dto.UserResponse;

public interface UserService {

    User findUser(Long userId);

    User findLoginUser();

    UserResponse getMyInfo();
}
