package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회차 id 하나만 담는 요청 body */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class SessionIdRequest {

    private Long sessionId;

    public SessionIdRequest(Long sessionId) {
        this.sessionId = sessionId;
    }
}
