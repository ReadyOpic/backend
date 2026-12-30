package jjs.project.opic.domain.common;

import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 예문에 나온, 알아두면 좋은 표현(또는 전치사 설명) 하나. Sentence에 JSON으로 저장된다.
// equals가 없으면 Hibernate가 바뀐 줄 알고 조회할 때마다 UPDATE를 보내므로 @EqualsAndHashCode가 필요하다.
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class Expression {

    private String expression;   // be going to ~
    private String meaning;      // ~할 예정이다
    private String explanation;  // 언제, 왜 쓰는지

    public Expression(String expression, String meaning, String explanation) {
        this.expression = expression;
        this.meaning = meaning;
        this.explanation = explanation;
    }
}
