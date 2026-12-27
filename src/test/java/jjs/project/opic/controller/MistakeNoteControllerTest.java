package jjs.project.opic.controller;

import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.MistakeNoteDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.security.oauth2.CustomOAuth2UserService;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginFailureHandler;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginSuccessHandler;
import jjs.project.opic.service.MistakeNoteService;
import jjs.project.opic.support.SecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 오답노트 API
@WebMvcTest(MistakeNoteController.class)
@MockitoBean(types = {JpaMetamodelMappingContext.class, // OPicApplication의 @EnableJpaAuditing 때문에 필요
        CustomOAuth2UserService.class, OAuth2LoginSuccessHandler.class, OAuth2LoginFailureHandler.class})
@Import(SecurityTestConfig.class)
@WithMockUser(username = "1", authorities = "ROLE_USER")
class MistakeNoteControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean MistakeNoteService mistakeNoteService;

    @Test
    void 목록은_고른_유형으로_조회한다() throws Exception {
        when(mistakeNoteService.getMistakeNotes(HighlightType.TENSE)).thenReturn(List.of(
                MistakeNoteDto.Response.builder().mistakeNoteId(7L).type(HighlightType.TENSE)
                        .original("go").correction("went").mistakeCount(3).build()));

        send("/mistake/list", "{\"type\":\"TENSE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_MISTAKE_NOTES"))
                .andExpect(jsonPath("$.data[0].mistakeNoteId").value(7))
                .andExpect(jsonPath("$.data[0].correction").value("went"))
                .andExpect(jsonPath("$.data[0].mistakeCount").value(3));
    }

    @Test
    void 유형을_비우면_전체를_조회한다() throws Exception {
        send("/mistake/list", "{}").andExpect(status().isOk());
        verify(mistakeNoteService).getMistakeNotes(null);
    }

    @Test
    void 없는_유형이면_400() throws Exception {
        send("/mistake/list", "{\"type\":\"SPELLING\"}").andExpect(status().isBadRequest());
        verifyNoInteractions(mistakeNoteService);
    }

    @Test
    void 복습과_외웠어요는_id를_body로_받는다() throws Exception {
        send("/mistake/review", "{\"mistakeNoteId\":7}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("REVIEW_MISTAKE_NOTE"));
        send("/mistake/memorize", "{\"mistakeNoteId\":7}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("MEMORIZE_MISTAKE_NOTE"));
        verify(mistakeNoteService).reviewMistakeNote(7L);
        verify(mistakeNoteService).memorizeMistakeNote(7L);
    }

    @Test
    void 없는_표현이면_404() throws Exception {
        doThrow(new NotFoundException("오답노트에 없는 표현입니다: 9")).when(mistakeNoteService).memorizeMistakeNote(9L);
        send("/mistake/memorize", "{\"mistakeNoteId\":9}").andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void 로그인하지_않으면_401() throws Exception {
        send("/mistake/list", "{}").andExpect(status().isUnauthorized());
        verifyNoInteractions(mistakeNoteService);
    }

    private ResultActions send(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
