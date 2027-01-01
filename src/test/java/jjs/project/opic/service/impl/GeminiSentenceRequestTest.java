package jjs.project.opic.service.impl;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.sun.net.httpserver.HttpServer;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.exception.GeminiException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 문장 연습이 Gemini에 보내는 요청과 응답 해석. 내 PC에 띄운 가짜 서버로 확인한다. (실제 Gemini는 부르지 않는다)
class GeminiSentenceRequestTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private HttpServer server;
    private GeminiServiceImpl gemini;
    private volatile String reply;
    private volatile String requestBody;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requestBody = new String(exchange.getRequestBody().readAllBytes(), "UTF-8");
            byte[] body = JSON.writeValueAsBytes(Map.of("candidates",
                    List.of(Map.of("content", Map.of("role", "model", "parts", List.of(Map.of("text", reply)))))));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        gemini = new GeminiServiceImpl("test-key", "test-model", JSON);
        ReflectionTestUtils.setField(gemini, "client", Client.builder().apiKey("test-key")
                .httpOptions(HttpOptions.builder().baseUrl("http://localhost:" + server.getAddress().getPort()).build()).build());
    }

    @AfterEach
    void tearDown() {
        gemini.close();
        server.stop(0);
    }

    @Test
    void 스키마에서_영어가_한국어보다_먼저_나간다() {
        reply = sentences(1);
        gemini.generateSentences(1, false, null, List.of());

        assertThat(requestBody.indexOf("\"english\":")).isPositive().isLessThan(requestBody.indexOf("\"korean\":"));
        assertThat(requestBody.indexOf("\"korean\":")).isLessThan(requestBody.indexOf("\"alternatives\":"));
    }

    @Test
    void 프롬프트의_빈칸이_제자리에_채워진다() {
        reply = sentences(5);
        gemini.generateSentences(5, true, List.of(ExamTopic.PARKS), List.of("I saved 100% of it."));

        assertThat(prompt()).contains("Create 5 pairs", "about: going to parks.", "in one sentence of 5 to 8 easy words",
                "I saved 100% of it.").doesNotContain("%s", "%d");
    }

    @Test
    void 예문이_모자라거나_비면_GeminiException() {
        reply = sentences(4);
        assertThatThrownBy(() -> gemini.generateSentences(5, false, null, List.of())).isInstanceOf(GeminiException.class);
        reply = "{\"sentences\":[{\"english\":\" \",\"korean\":\"안녕\"}]}";
        assertThatThrownBy(() -> gemini.generateSentences(1, false, null, List.of())).isInstanceOf(GeminiException.class);
    }

    @Test
    void 예문_목록에_null이_섞여도_GeminiException() {
        reply = "{\"sentences\":[null]}";
        assertThatThrownBy(() -> gemini.generateSentences(1, false, null, List.of())).isInstanceOf(GeminiException.class);
    }

    @Test
    void 녹음_분석은_단어에_번호를_붙여_보내고_응답을_읽는다() {
        reply = "{\"transcript\":\"I\",\"words\":[{\"number\":1,\"status\":\"GOOD\",\"heard\":\"I\",\"feedback\":\"\"}],\"feedback\":\"좋아요\"}";
        GeminiDto.SentenceAnalysis analysis = gemini.analyzeSentence(List.of("I", "100%"), new byte[]{1}, "audio/wav");

        assertThat(prompt()).contains("1. I\n2. 100%");
        assertThat(analysis.getWords()).singleElement().satisfies(word -> assertThat(word.getStatus()).isEqualTo("GOOD"));
    }

    private String prompt() {
        JsonNode request = JSON.readTree(requestBody);
        return request.at("/contents/0/parts/0/text").asString();
    }

    private static String sentences(int count) {
        return JSON.writeValueAsString(Map.of("sentences", java.util.Collections.nCopies(count,
                Map.of("english", "I go.", "korean", "나는 가."))));
    }
}
