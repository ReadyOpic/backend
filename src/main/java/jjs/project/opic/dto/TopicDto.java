package jjs.project.opic.dto;

import jjs.project.opic.domain.enums.ExamTopic;
import lombok.Getter;

/** 시작 화면의 주제 선택지 하나 */
@Getter
public class TopicDto {

    private final String code;
    private final String label;

    public TopicDto(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TopicDto from(ExamTopic topic) {
        return new TopicDto(topic.name(), topic.getLabel());
    }
}
