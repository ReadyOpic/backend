package jjs.project.opic.controller;

import jjs.project.opic.dto.AudioFileDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.SessionSummaryDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.service.HistoryService;
import jjs.project.opic.security.oauth2.CustomOAuth2UserService;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginFailureHandler;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginSuccessHandler;
import jjs.project.opic.support.SecurityTestConfig;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 마이페이지 · 듣기 API */
@WebMvcTest({HistoryController.class, AudioController.class})
@MockitoBean(types = {JpaMetamodelMappingContext.class, // OPicApplication의 @EnableJpaAuditing 때문에 필요
        CustomOAuth2UserService.class, OAuth2LoginSuccessHandler.class, OAuth2LoginFailureHandler.class})
@Import(SecurityTestConfig.class)
@WithMockUser(username = "1", authorities = "ROLE_USER") // 로그인한 상태로 호출 (로그인 없는 경우는 SecurityTest)
class HistoryControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean HistoryService historyService;

    @Test
    void 회차_목록() throws Exception {
        when(historyService.getHistory()).thenReturn(List.of(
                SessionSummaryDto.builder().sessionId(2L).roundNo(2).beginnerMode(true).build(),
                SessionSummaryDto.builder().sessionId(1L).roundNo(1).estimatedLevel("IM1").build()));

        mockMvc.perform(get("/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_HISTORY"))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].beginnerMode").value(true))
                .andExpect(jsonPath("$.data[1].estimatedLevel").value("IM1"));
    }

    @Test
    void 회차_상세() throws Exception {
        when(historyService.getSessionDetail(3L)).thenReturn(SessionFeedbackResponse.builder()
                .sessionId(3L).roundNo(1).answers(List.of()).build());

        mockMvc.perform(get("/history/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_SESSION"))
                .andExpect(jsonPath("$.data.sessionId").value(3));
    }

    @Test
    void 회차_상세_id가_숫자가_아니면_400() throws Exception {
        mockMvc.perform(get("/history/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("요청 값의 형식이 올바르지 않습니다."));
        verifyNoInteractions(historyService);
    }

    @Test
    void 회차_상세_없으면_404() throws Exception {
        when(historyService.getSessionDetail(9L)).thenThrow(new NotFoundException("회차가 없습니다: 9"));

        mockMvc.perform(get("/history/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("회차가 없습니다: 9"));
    }

    @Test
    void 듣기는_ResponseData로_감싸지_않고_오디오를_그대로_보낸다() throws Exception {
        byte[] wav = {82, 73, 70, 70};
        when(historyService.getAudio(5L)).thenReturn(new AudioFileDto(new ByteArrayResource(wav), "audio/wav"));

        mockMvc.perform(get("/audio/5"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "audio/wav"))
                .andExpect(content().bytes(wav));
    }

    @Test
    void 듣기_파일이_없으면_JSON_404() throws Exception {
        when(historyService.getAudio(5L)).thenThrow(new NotFoundException("음성 파일이 없습니다: x.wav"));

        mockMvc.perform(get("/audio/5"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
