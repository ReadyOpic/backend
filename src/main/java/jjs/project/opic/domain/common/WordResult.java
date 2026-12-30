package jjs.project.opic.domain.common;

import jjs.project.opic.domain.enums.WordStatus;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 문장 연습에서 단어 하나의 피드백. Sentence에 JSON으로 저장된다.
// equals가 없으면 Hibernate가 바뀐 줄 알고 조회할 때마다 UPDATE를 보내므로 @EqualsAndHashCode가 필요하다.
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class WordResult {

    private String word;
    private WordStatus status;
    private String heard;     // 실제로 들린 말 (빼먹었으면 비어 있다)
    private String feedback;  // 고칠 점 (잘 말했으면 비어 있다)

    public WordResult(String word, WordStatus status, String heard, String feedback) {
        this.word = word;
        this.status = status;
        this.heard = heard;
        this.feedback = feedback;
    }
}
