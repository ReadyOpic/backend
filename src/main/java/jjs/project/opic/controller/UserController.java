package jjs.project.opic.controller;

import jjs.project.opic.dto.UserResponse;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import jjs.project.opic.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;


    /** 로그인한 사용자 정보 (이름, 사진) [JWT O] */
    @GetMapping("/users")
    public ResponseEntity<ResponseData<UserResponse>> findMyInfo() {
        UserResponse userResponse = userService.getMyInfo();
        return ResponseData.toResponseEntity(ResponseCode.READ_USER, userResponse);
    }
}
