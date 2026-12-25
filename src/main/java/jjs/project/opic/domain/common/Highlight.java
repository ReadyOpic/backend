package jjs.project.opic.domain.common;

import jjs.project.opic.domain.enums.HighlightType;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 답변 원문(transcript)에서 고칠 부분 하나. Answer에 JSON으로 저장된다.
// equals가 없으면 Hibernate가 바뀐 줄 알고 조회할 때마다 UPDATE를 보내므로 @EqualsAndHashCode가 필요하다.
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class Highlight {

    private HighlightType type;
    // transcript에서의 위치: start 이상 end 미만
    private int start;
    private int end;
    private String correction;   // 고친 표현 (영어)
    private String explanation;  // 짧은 설명 (한국어)

    public Highlight(HighlightType type, int start, int end, String correction, String explanation) {
        this.type = type;
        this.start = start;
        this.end = end;
        this.correction = correction;
        this.explanation = explanation;
    }
}
