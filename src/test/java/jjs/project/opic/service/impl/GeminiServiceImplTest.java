package jjs.project.opic.service.impl;

import jjs.project.opic.exception.GeminiException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** API 키가 없으면 네트워크에 나가기 전에 알아보기 쉬운 오류를 낸다. (실제 Gemini는 부르지 않는다) */
class GeminiServiceImplTest {

    @Test
    void API_키가_없으면_GeminiException() {
        GeminiServiceImpl gemini = new GeminiServiceImpl("", "test-model", JsonMapper.builder().build());

        assertThatThrownBy(() -> gemini.generateQuestions(10, false, null))
                .isInstanceOf(GeminiException.class)
                .hasMessageContaining("GEMINI_API_KEY");
        assertThatThrownBy(() -> gemini.summarize("report", true))
                .isInstanceOf(GeminiException.class)
                .hasMessageContaining("GEMINI_API_KEY");
    }
}
