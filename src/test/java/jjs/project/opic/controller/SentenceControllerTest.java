package jjs.project.opic.controller;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.WordStatus;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.SentenceDto;
import jjs.project.opic.security.oauth2.CustomOAuth2UserService;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginFailureHandler;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginSuccessHandler;
import jjs.project.opic.service.SentenceService;
import jjs.project.opic.support.SecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 문장 연습 API
@WebMvcTest(SentenceController.class)
@MockitoBean(types = {JpaMetamodelMappingContext.class, // OPicApplication의 @EnableJpaAuditing 때문에 필요
        CustomOAuth2UserService.class, OAuth2LoginSuccessHandler.class, OAuth2LoginFailureHandler.class})
@Import(SecurityTestConfig.class)
@WithMockUser(username = "1", authorities = "ROLE_USER")
class SentenceControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean SentenceService sentenceService;

    @Test
    void 시작하면_예문을_돌려준다() throws Exception {
        when(sentenceService.startPractice(true, List.of(ExamTopic.MOVIES)))
                .thenReturn(List.of(new SentenceDto.Response(7L, "나는 영화를 봐.", "I watch movies.", List.of(),
                        List.of(new SentenceDto.ExpressionResponse("watch movies", "영화를 보다", "취미를 말할 때 써요.")), List.of())));

        mockMvc.perform(post("/sentences").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"beginnerMode\":true,\"topics\":[\"MOVIES\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("CREATED_SENTENCES"))
                .andExpect(jsonPath("$.data[0].sentenceId").value(7))
                .andExpect(jsonPath("$.data[0].english").value("I watch movies."))
                .andExpect(jsonPath("$.data[0].expressions[0].meaning").value("영화를 보다"));
    }

    @Test
    void 녹음을_올리면_단어별_피드백을_돌려준다() throws Exception {
        when(sentenceService.analyzeRecording(eq(7L), eq("I watch movies."), any())).thenReturn(new SentenceDto.FeedbackResponse("I wash",
                List.of(new SentenceDto.WordResponse("watch", WordStatus.WRONG, "wash", "watch예요.")), "좋아요."));

        mockMvc.perform(multipart("/sentences/feedback").file(audio()).param("sentenceId", "7").param("english", "I watch movies."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_SENTENCE_FEEDBACK"))
                .andExpect(jsonPath("$.data.words[0].status").value("WRONG"))
                .andExpect(jsonPath("$.data.words[0].heard").value("wash"));
    }

    @Test
    void 연습_목록과_상세를_돌려준다() throws Exception {
        when(sentenceService.getPractices()).thenReturn(List.of(
                new SentenceDto.PracticeSummaryResponse(3L, null, false, "영화 보기", 5, 2)));
        when(sentenceService.getPracticeDetail(3L)).thenReturn(new SentenceDto.PracticeDetailResponse(3L, null, false, null,
                List.of(new SentenceDto.DetailResponse(7L, "나는 영화를 봐.", "I watch movies.", List.of(), List.of(), null))));

        mockMvc.perform(get("/sentences/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].practiceId").value(3))
                .andExpect(jsonPath("$.data[0].recordedCount").value(2));
        mockMvc.perform(post("/sentences/detail").contentType(MediaType.APPLICATION_JSON).content("{\"practiceId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sentences[0].sentenceId").value(7));
    }

    @Test
    void 듣기는_오디오를_그대로_보낸다() throws Exception {
        when(sentenceService.getAudio(7L)).thenReturn(new AnswerDto.AudioFile(new ByteArrayResource(new byte[]{1, 2}), "audio/wav"));

        mockMvc.perform(post("/sentences/audio").contentType(MediaType.APPLICATION_JSON).content("{\"sentenceId\":7}"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("audio/wav"))
                .andExpect(content().bytes(new byte[]{1, 2}));
    }

    @Test
    void 없는_주제면_400() throws Exception {
        mockMvc.perform(post("/sentences").contentType(MediaType.APPLICATION_JSON).content("{\"topics\":[\"NOPE\"]}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(sentenceService);
    }

    @Test
    @WithAnonymousUser
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(multipart("/sentences/feedback").file(audio()).param("sentenceId", "7"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(sentenceService);
    }

    private static MockMultipartFile audio() {
        return new MockMultipartFile("audio", "a.wav", "audio/wav", new byte[]{1});
    }
}
