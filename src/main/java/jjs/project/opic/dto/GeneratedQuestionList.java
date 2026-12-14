package jjs.project.opic.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/** Gemini 문제 생성 응답 {"questions": [...]} */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
public class GeneratedQuestionList {

    private List<GeneratedQuestion> questions;

    public GeneratedQuestionList(List<GeneratedQuestion> questions) {
        this.questions = questions;
    }
}
