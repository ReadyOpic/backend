package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 시작 버튼 요청. 초보자 모드를 켰는지 담는다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class ExamStartRequest {

    private boolean beginnerMode;

    public ExamStartRequest(boolean beginnerMode) {
        this.beginnerMode = beginnerMode;
    }
}
