package jjs.project.opic.service.impl;

import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.common.HighlightListConverter;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.GeminiDto;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Gemini가 짚어 준 표현을 답변 원문에서 찾는 부분. Gemini 응답 JSON 해석과 DB 저장 형식도 같이 확인한다.
class HighlightLocatorTest {

    @Test
    void Gemini_JSON을_읽어서_원문_위치를_찾는다() {
        String json = """
                {"transcript": "Yesterday I go to the park. It was very funny place.",
                 "grammarFeedback": "g", "deliveryFeedback": "d", "improvedAnswer": "i", "score": 60,
                 "issues": [
                   {"original": "funny place", "sentence": "It was very funny place.", "type": "AWKWARD",
                    "correction": "fun place", "explanation": "재미있는 곳은 fun이에요."},
                   {"original": "go", "sentence": "Yesterday I go to the park.", "type": "TENSE",
                    "correction": "went", "explanation": "어제 일이라 과거형이에요."}]}
                """;
        GeminiDto.AnswerAnalysis analysis = JsonMapper.builder().build().readValue(json, GeminiDto.AnswerAnalysis.class);

        List<Highlight> result = HighlightLocator.locate(analysis.getTranscript(), analysis.getIssues());

        assertThat(texts(analysis.getTranscript(), result)).containsExactly("go", "funny place"); // 원문 순서로 정렬
        assertThat(result.getFirst().getType()).isEqualTo(HighlightType.TENSE);
        assertThat(result.getFirst().getCorrection()).isEqualTo("went");
        assertThat(result.getFirst().getExplanation()).isEqualTo("어제 일이라 과거형이에요.");
        assertThat(result.getLast().getType()).isEqualTo(HighlightType.AWKWARD);
    }

    @Test
    void 같은_단어가_여러_번_나오면_알려_준_문장_안에서_찾는다() {
        String transcript = "I go there often. Last week I go alone.";

        List<Highlight> result = HighlightLocator.locate(transcript, List.of(tense("go", "Last week I go alone.")));

        assertThat(result).singleElement().satisfies(h -> assertThat(h.getStart()).isEqualTo(transcript.lastIndexOf("go")));
    }

    @Test
    void 같은_문장에_같은_오류가_두_번이면_각각_표시한다() {
        String transcript = "I go home and go out.";

        assertThat(HighlightLocator.locate(transcript, List.of(tense("go", transcript), tense("go", transcript))))
                .extracting(Highlight::getStart).containsExactly(2, 14);
    }

    @Test
    void 다른_단어의_일부는_표시하지_않는다() {
        assertThat(HighlightLocator.locate("It's a good goal.", List.of(tense("go", null), tense("it", null)))).isEmpty();
    }

    @Test
    void 대소문자_공백_따옴표_모양이_달라도_찾는다() {
        String transcript = "Well, I don’t  Went there (yesterday).";

        assertThat(texts(transcript, HighlightLocator.locate(transcript, List.of(tense("i don't went", null)))))
                .containsExactly("I don’t  Went");
    }

    @Test
    void 어색한_문장_안의_시제_오류는_둘_다_표시한다() {
        String transcript = "Yesterday I go to there with friend.";

        List<Highlight> result = HighlightLocator.locate(transcript, List.of(
                tense("go", transcript), awkward(transcript)));

        assertThat(texts(transcript, result)).containsExactly(transcript, "go"); // 바깥쪽이 먼저
    }

    @Test
    void 일부만_겹치면_먼저_온_것만_남긴다() {
        assertThat(texts("I go to home.", HighlightLocator.locate("I go to home.",
                List.of(awkward("go to"), awkward("to home"))))).containsExactly("go to");
    }

    @Test
    void 쓸_수_없는_항목은_빼고_나머지는_살린다() {
        List<Highlight> result = HighlightLocator.locate("I go home.", Arrays.asList(
                null,
                tense(null, null),
                tense(" ", null),
                tense("not in transcript", null),
                new GeminiDto.AnswerIssue("home", null, "SPELLING", "house", "e"),
                new GeminiDto.AnswerIssue("home", null, null, "house", "e"),
                new GeminiDto.AnswerIssue("home", null, "AWKWARD", "home", "고친 게 없음"),
                tense("go", "이 문장은 원문에 없음")));

        assertThat(texts("I go home.", result)).containsExactly("go");
    }

    @Test
    void 원문이나_목록이_없으면_빈_목록() {
        assertThat(HighlightLocator.locate(null, List.of(tense("go", null)))).isEmpty();
        assertThat(HighlightLocator.locate("I go.", null)).isEmpty();
    }

    @Test
    void DB에_JSON으로_저장했다가_그대로_읽는다() {
        HighlightListConverter converter = new HighlightListConverter();
        List<Highlight> highlights = List.of(new Highlight(HighlightType.TENSE, 2, 4, "went", "과거형이에요."));

        assertThat(converter.convertToEntityAttribute(converter.convertToDatabaseColumn(highlights))).isEqualTo(highlights);
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    private static GeminiDto.AnswerIssue tense(String original, String sentence) {
        return new GeminiDto.AnswerIssue(original, sentence, "TENSE", "fixed", "설명");
    }

    private static GeminiDto.AnswerIssue awkward(String original) {
        return new GeminiDto.AnswerIssue(original, null, "AWKWARD", "fixed", "설명");
    }

    private static List<String> texts(String transcript, List<Highlight> highlights) {
        return highlights.stream().map(h -> transcript.substring(h.getStart(), h.getEnd())).toList();
    }
}
