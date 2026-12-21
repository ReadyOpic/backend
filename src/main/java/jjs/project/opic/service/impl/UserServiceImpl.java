package jjs.project.opic.service.impl;

import jjs.project.opic.domain.User;
import jjs.project.opic.dto.UserDto;
import jjs.project.opic.exception.UnauthorizedException;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.service.UserService;
import jjs.project.opic.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;


    // userId로 회원 찾기 (없으면 401: 다시 로그인)
    @Transactional(readOnly = true)
    @Override
    public User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("회원 정보가 없습니다. 다시 로그인해 주세요."));
    }

    // 지금 로그인한 회원 (JWT의 userId)
    @Transactional(readOnly = true)
    @Override
    public User findLoginUser() {
        return findUser(SecurityUtil.getCurrentMemberId());
    }

    // 내 정보 조회
    @Transactional(readOnly = true)
    @Override
    public UserDto.Response getMyInfo() {
        return new UserDto.Response(findLoginUser());
    }
}
