package jjs.project.opic.service.impl;

import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.dto.GeminiDto;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 하이라이트 위치 찾기에서 생길 수 있는 예상 버그
class HighlightLocatorEdgeCaseTest {

    @Test
    void 똑같은_문장을_두_번_말하면_두_번_다_표시한다() {
        String transcript = "Yesterday I go there. Yesterday I go there.";

        assertThat(HighlightLocator.locate(transcript, List.of(
                tense("go", "Yesterday I go there."), tense("go", "Yesterday I go there."))))
                .extracting(Highlight::getStart).containsExactly(12, 34);
    }

    // Gemini가 문장을 옮길 때 um 같은 말을 빼면 문장을 원문에서 못 찾는다
    @Test
    void 문장을_못_찾고_같은_단어가_여러_번이면_맞는_표현을_틀렸다고_표시하지_않는다() {
        String transcript = "I usually go to the park. Yesterday I, um, go to the park.";

        assertThat(HighlightLocator.locate(transcript, List.of(tense("go", "Yesterday I go to the park."))))
                .extracting(Highlight::getStart).doesNotContain(transcript.indexOf("go"));
    }

    @Test
    void 한_번뿐인_오류를_Gemini가_두_번_보내도_다른_자리에_표시하지_않는다() {
        String transcript = "Yesterday I go there. I go there every day.";

        assertThat(HighlightLocator.locate(transcript, List.of(
                tense("go", "Yesterday I go there."), tense("go", "Yesterday I go there."))))
                .extracting(Highlight::getStart).containsExactly(12);
    }

    @Test
    void 문장부호나_정규식_기호가_섞여도_찾는다() {
        for (String original : List.of("friend.", "$5 (five", "C++", "\"cool\"", "\\E.*", "well-known")) {
            String transcript = "So, " + original + " is it";
            assertThat(HighlightLocator.locate(transcript, List.of(tense(original, null))))
                    .as(original).singleElement()
                    .satisfies(h -> assertThat(transcript.substring(h.getStart(), h.getEnd())).isEqualTo(original));
        }
    }

    @Test
    void 이모지나_한글이_앞에_있어도_위치가_밀리지_않는다() {
        String transcript = "음… 😀 Yesterday I go there.";

        assertThat(HighlightLocator.locate(transcript, List.of(tense("go", null)))).singleElement()
                .satisfies(h -> assertThat(transcript.substring(h.getStart(), h.getEnd())).isEqualTo("go"));
    }

    // Gemini가 원문과 고친 표현의 따옴표 모양을 다르게 주면, 고친 게 없는데도 틀렸다고 표시된다
    @Test
    void 고친_표현이_따옴표_모양만_다르면_표시하지_않는다() {
        assertThat(HighlightLocator.locate("I don't like it.", List.of(
                new GeminiDto.AnswerIssue("don't", null, "AWKWARD", "don’t", "설명")))).isEmpty();
    }

    private static GeminiDto.AnswerIssue tense(String original, String sentence) {
        return new GeminiDto.AnswerIssue(original, sentence, "TENSE", "fixed", "설명");
    }
}
