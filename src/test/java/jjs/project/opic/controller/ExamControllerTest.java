package jjs.project.opic.controller;

import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.dto.AnswerFeedbackDto;
import jjs.project.opic.dto.AnswerUploadResponse;
import jjs.project.opic.dto.ExamStartResponse;
import jjs.project.opic.dto.QuestionDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.UnfinishedExamResponse;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.GeminiException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.service.ExamService;
import jjs.project.opic.security.oauth2.CustomOAuth2UserService;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginFailureHandler;
import jjs.project.opic.security.oauth2.handler.OAuth2LoginSuccessHandler;
import jjs.project.opic.support.SecurityTestConfig;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 시험 API의 HTTP 상태 코드, ResponseData 형태, 오류 응답을 확인한다. 서비스는 mock이라 Gemini를 부르지 않는다. */
@WebMvcTest(ExamController.class)
@MockitoBean(types = {JpaMetamodelMappingContext.class, // OPicApplication의 @EnableJpaAuditing 때문에 필요
        CustomOAuth2UserService.class, OAuth2LoginSuccessHandler.class, OAuth2LoginFailureHandler.class})
@Import(SecurityTestConfig.class)
@WithMockUser(username = "1", authorities = "ROLE_USER") // 로그인한 상태로 호출 (로그인 없는 경우는 SecurityTest)
class ExamControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean ExamService examService;

    @Test
    void 시작_초보자모드_요청을_서비스에_넘기고_201로_감싼다() throws Exception {
        when(examService.startExam(true, null)).thenReturn(new ExamStartResponse(1L, true,
                List.of(new QuestionDto(11L, 1, "묘사", "Q1", "I like it / and I go."))));

        mockMvc.perform(post("/exams").contentType(MediaType.APPLICATION_JSON).content("{\"beginnerMode\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.code").value("CREATED_EXAM"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.data.sessionId").value(1))
                .andExpect(jsonPath("$.data.beginnerMode").value(true))
                .andExpect(jsonPath("$.data.questions[0].sampleAnswer").value("I like it / and I go."));
    }

    @Test
    void 시작_body가_없으면_일반모드() throws Exception {
        when(examService.startExam(false, null)).thenReturn(new ExamStartResponse(2L, false, List.of()));

        mockMvc.perform(post("/exams"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.beginnerMode").value(false));
        verify(examService).startExam(false, null);
    }

    @Test
    void 시작_Gemini_실패는_502() throws Exception {
        when(examService.startExam(false, null)).thenThrow(new GeminiException("Gemini 호출 실패 (429): quota", null));

        mockMvc.perform(post("/exams"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.code").value("GEMINI_ERROR"))
                .andExpect(jsonPath("$.message").value("Gemini 호출 실패 (429): quota"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void 시작_JSON이_깨지면_400() throws Exception {
        mockMvc.perform(post("/exams").contentType(MediaType.APPLICATION_JSON).content("{beginnerMode:"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("요청 본문을 읽을 수 없습니다."));
    }

    @Test
    void 답변_업로드는_202() throws Exception {
        MockMultipartFile audio = new MockMultipartFile("audio", "q1.wav", "audio/wav", new byte[]{1, 2});
        when(examService.submitAnswer(eq(1L), eq(11L), any())).thenReturn(new AnswerUploadResponse(5L, 11L, AnswerStatus.UPLOADED));

        mockMvc.perform(multipart("/exams/answer").file(audio).param("sessionId", "1").param("questionId", "11"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.code").value("ACCEPTED_ANSWER"))
                .andExpect(jsonPath("$.data.answerId").value(5))
                .andExpect(jsonPath("$.data.status").value("UPLOADED"));
    }

    @Test
    void 답변_업로드_파라미터_누락은_400이고_서비스를_부르지_않는다() throws Exception {
        MockMultipartFile audio = new MockMultipartFile("audio", "q1.wav", "audio/wav", new byte[]{1});

        mockMvc.perform(multipart("/exams/answer").file(audio).param("sessionId", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        verifyNoInteractions(examService);
    }

    @Test
    void 답변_업로드_id_형식이_틀리면_400() throws Exception {
        MockMultipartFile audio = new MockMultipartFile("audio", "q1.wav", "audio/wav", new byte[]{1});

        mockMvc.perform(multipart("/exams/answer").file(audio).param("sessionId", "abc").param("questionId", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("요청 값의 형식이 올바르지 않습니다."));
    }

    @Test
    void 답변_업로드_서비스의_BadRequest_메시지를_그대로_보여준다() throws Exception {
        MockMultipartFile audio = new MockMultipartFile("audio", "a.txt", "text/plain", new byte[]{1});
        when(examService.submitAnswer(eq(1L), eq(11L), any()))
                .thenThrow(new BadRequestException("오디오 파일만 업로드할 수 있습니다: text/plain"));

        mockMvc.perform(multipart("/exams/answer").file(audio).param("sessionId", "1").param("questionId", "11"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("오디오 파일만 업로드할 수 있습니다: text/plain"));
    }

    @Test
    void 문제별_피드백은_body의_answerId를_쓴다() throws Exception {
        when(examService.getAnswerFeedback(5L)).thenReturn(AnswerFeedbackDto.builder()
                .questionId(11L).orderNo(1).answerId(5L).status(AnswerStatus.DONE)
                .transcript("I like music.").deliveryFeedback("톤 안정적").score(70).build());

        mockMvc.perform(post("/exams/answer/feedback").contentType(MediaType.APPLICATION_JSON).content("{\"answerId\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_ANSWER_FEEDBACK"))
                .andExpect(jsonPath("$.data.answerId").value(5))
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.transcript").value("I like music."));
    }

    @Test
    void 문제별_피드백_없는_답변은_404() throws Exception {
        when(examService.getAnswerFeedback(99L)).thenThrow(new NotFoundException("답변이 없습니다: 99"));

        mockMvc.perform(post("/exams/answer/feedback").contentType(MediaType.APPLICATION_JSON).content("{\"answerId\":99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("답변이 없습니다: 99"));
    }

    @Test
    void 이어하기_회차가_있으면_시작위치와_함께_준다() throws Exception {
        when(examService.getUnfinishedExam()).thenReturn(new UnfinishedExamResponse(4L, true,
                List.of(new QuestionDto(11L, 1, "묘사", "Q1", "I like it.")), 1, 1));

        mockMvc.perform(get("/exams/unfinished"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("READ_UNFINISHED_EXAM"))
                .andExpect(jsonPath("$.data.sessionId").value(4))
                .andExpect(jsonPath("$.data.beginnerMode").value(true))
                .andExpect(jsonPath("$.data.answeredCount").value(1))
                .andExpect(jsonPath("$.data.startIndex").value(1));
    }

    @Test
    void 이어하기_회차가_없으면_data가_null() throws Exception {
        when(examService.getUnfinishedExam()).thenReturn(null);

        mockMvc.perform(get("/exams/unfinished"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void 새로하기는_끝내지_않은_회차를_지운다() throws Exception {
        mockMvc.perform(delete("/exams/unfinished"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("DELETE_UNFINISHED_EXAM"));
        verify(examService).deleteUnfinishedExams();
    }

    @Test
    void 끝내기는_body의_sessionId를_쓴다() throws Exception {
        when(examService.completeExam(7L)).thenReturn(SessionFeedbackResponse.builder()
                .sessionId(7L).roundNo(3).estimatedLevel("IM2").overallFeedback("좋아요").answers(List.of()).build());

        mockMvc.perform(post("/exams/complete").contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMPLETE_EXAM"))
                .andExpect(jsonPath("$.data.roundNo").value(3))
                .andExpect(jsonPath("$.data.estimatedLevel").value("IM2"));
    }

    @Test
    void 끝내기_없는_회차는_404() throws Exception {
        when(examService.completeExam(99L)).thenThrow(new NotFoundException("회차가 없습니다: 99"));

        mockMvc.perform(post("/exams/complete").contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("회차가 없습니다: 99"));
    }

    @Test
    void 예상하지_못한_예외는_500이고_내부_메시지를_숨긴다() throws Exception {
        when(examService.getFeedback(1L)).thenThrow(new IllegalStateException("db password=secret"));

        mockMvc.perform(get("/exams/1/feedback"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("ERROR - 서버 내부 오류"));
    }

    @Test
    void 없는_경로는_404로_감싼다() throws Exception {
        mockMvc.perform(get("/no-such-path"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
