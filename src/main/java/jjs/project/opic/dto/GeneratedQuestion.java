package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Gemini가 생성한 문제 1개 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class GeneratedQuestion {

    private String type;
    private String content;
    /** 초보자 모드일 때만 채워진다. */
    private String sampleAnswer;

    public GeneratedQuestion(String type, String content) {
        this(type, content, null);
    }

    public GeneratedQuestion(String type, String content, String sampleAnswer) {
        this.type = type;
        this.content = content;
        this.sampleAnswer = sampleAnswer;
    }
}
