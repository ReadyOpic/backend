package jjs.project.opic.dto;

import jjs.project.opic.domain.enums.ExamTopic;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/** 시작 버튼 요청. 초보자 모드를 켰는지, 어떤 주제들로 연습할지(여러 개 가능, 비면 전체/랜덤) 담는다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class ExamStartRequest {

    private boolean beginnerMode;
    /** 고른 주제들. 비어 있거나 null이면 전체/랜덤 */
    private List<ExamTopic> topics;

    public ExamStartRequest(boolean beginnerMode, List<ExamTopic> topics) {
        this.beginnerMode = beginnerMode;
        this.topics = topics;
    }
}
