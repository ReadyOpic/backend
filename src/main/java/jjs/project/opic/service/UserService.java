package jjs.project.opic.service;

import jjs.project.opic.domain.User;
import jjs.project.opic.dto.UserDto;

public interface UserService {

    User findUser(Long userId);

    User findLoginUser();

    UserDto.Response getMyInfo();
}
