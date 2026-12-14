package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 답변 id 하나만 담는 요청 body */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class AnswerIdRequest {

    private Long answerId;

    public AnswerIdRequest(Long answerId) {
        this.answerId = answerId;
    }
}
