package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.Question;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.exception.GeminiException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.service.AudioStorageService;
import jjs.project.opic.service.GeminiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// 답변 1개 분석: 성공, 실패, 분석 도중 다시 녹음된 경우. Spring 없이 mock으로만 돌린다.
class AnswerAnalysisServiceImplTest {

    AnswerRepository answerRepository = mock(AnswerRepository.class);
    AudioStorageService audioStorageService = mock(AudioStorageService.class);
    GeminiService geminiService = mock(GeminiService.class);
    AnswerAnalysisServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AnswerAnalysisServiceImpl(answerRepository, audioStorageService, geminiService,
                new TransactionTemplate(mock(PlatformTransactionManager.class)));
        when(audioStorageService.readBytes(any())).thenReturn(new byte[]{1});
    }

    @Test
    void 성공하면_DONE과_결과를_저장한다() {
        Question q = question(null);
        Answer first = Answer.record(q, "a.wav", "audio/wav");
        Answer latest = Answer.record(q, "a.wav", "audio/wav");
        when(answerRepository.findWithQuestionById(1L)).thenReturn(Optional.of(first), Optional.of(latest));
        when(geminiService.analyzeAnswer("Q", null, new byte[]{1}, "audio/wav"))
                .thenReturn(new GeminiDto.AnswerAnalysis("hi", "g", "d", null, "better", 70));

        service.analyze(1L);

        assertThat(first.getStatus()).isEqualTo(AnswerStatus.ANALYZING);
        assertThat(latest.getStatus()).isEqualTo(AnswerStatus.DONE);
        assertThat(latest.getTranscript()).isEqualTo("hi");
        assertThat(latest.getScore()).isEqualTo(70);
        verify(answerRepository).save(latest);
    }

    @Test
    void 초보자_회차는_예시_답안을_Gemini에_넘긴다() {
        Question q = question("I like it / and I go.");
        when(answerRepository.findWithQuestionById(1L)).thenReturn(
                Optional.of(Answer.record(q, "a.wav", "audio/wav")), Optional.of(Answer.record(q, "a.wav", "audio/wav")));
        when(geminiService.analyzeAnswer(any(), any(), any(), any()))
                .thenReturn(new GeminiDto.AnswerAnalysis("hi", null, "d", "pause", null, 80));

        service.analyze(1L);

        verify(geminiService).analyzeAnswer("Q", "I like it / and I go.", new byte[]{1}, "audio/wav");
    }

    @Test
    void Gemini가_실패하면_FAILED와_메시지를_저장한다() {
        Question q = question(null);
        Answer latest = Answer.record(q, "a.wav", "audio/wav");
        when(answerRepository.findWithQuestionById(1L))
                .thenReturn(Optional.of(Answer.record(q, "a.wav", "audio/wav")), Optional.of(latest));
        when(geminiService.analyzeAnswer(any(), any(), any(), any()))
                .thenThrow(new GeminiException("Gemini 호출 실패 (503): overloaded", null));

        service.analyze(1L);

        assertThat(latest.getStatus()).isEqualTo(AnswerStatus.FAILED);
        assertThat(latest.getErrorMessage()).contains("503");
        verify(answerRepository).save(latest);
    }

    @Test
    void 녹음_파일을_못_읽어도_FAILED로_남긴다() {
        Question q = question(null);
        Answer latest = Answer.record(q, "a.wav", "audio/wav");
        when(answerRepository.findWithQuestionById(1L))
                .thenReturn(Optional.of(Answer.record(q, "a.wav", "audio/wav")), Optional.of(latest));
        when(audioStorageService.readBytes("a.wav")).thenThrow(new NotFoundException("음성 파일이 없습니다: a.wav"));

        service.analyze(1L);

        assertThat(latest.getStatus()).isEqualTo(AnswerStatus.FAILED);
        verifyNoInteractions(geminiService);
    }

    @Test
    void 분석_도중_다시_녹음되면_옛_결과를_버린다() {
        Question q = question(null);
        Answer old = Answer.record(q, "old.wav", "audio/wav");
        Answer reRecorded = Answer.record(q, "new.wav", "audio/wav");
        when(answerRepository.findWithQuestionById(1L)).thenReturn(Optional.of(old), Optional.of(reRecorded));
        when(geminiService.analyzeAnswer(any(), any(), any(), any()))
                .thenReturn(new GeminiDto.AnswerAnalysis("old", "g", "d", null, "i", 10));

        service.analyze(1L);

        assertThat(reRecorded.getStatus()).isEqualTo(AnswerStatus.UPLOADED);
        assertThat(reRecorded.getTranscript()).isNull();
        verify(answerRepository, times(1)).save(any()); // startAnalysis 저장 1번뿐
    }

    @Test
    void 분석_도중_다시_녹음된_뒤_실패해도_새_녹음은_건드리지_않는다() {
        Question q = question(null);
        Answer reRecorded = Answer.record(q, "new.wav", "audio/wav");
        when(answerRepository.findWithQuestionById(1L))
                .thenReturn(Optional.of(Answer.record(q, "old.wav", "audio/wav")), Optional.of(reRecorded));
        when(geminiService.analyzeAnswer(any(), any(), any(), any())).thenThrow(new RuntimeException("boom"));

        service.analyze(1L);

        assertThat(reRecorded.getStatus()).isEqualTo(AnswerStatus.UPLOADED);
        verify(answerRepository, never()).save(reRecorded);
    }

    @Test
    void 분석_도중_새로_하기로_지워지면_조용히_끝난다() {
        Question q = question(null);
        when(answerRepository.findWithQuestionById(1L))
                .thenReturn(Optional.of(Answer.record(q, "a.wav", "audio/wav")), Optional.empty());
        when(geminiService.analyzeAnswer(any(), any(), any(), any()))
                .thenReturn(new GeminiDto.AnswerAnalysis("hi", "g", "d", null, "i", 10));

        service.analyze(1L);

        verify(answerRepository, times(1)).save(any()); // startAnalysis 저장 1번뿐
    }

    @Test
    void 없는_답변은_NotFound() {
        when(answerRepository.findWithQuestionById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.analyze(1L)).isInstanceOf(NotFoundException.class);
    }

    private static Question question(String sampleAnswer) {
        Exam exam = Exam.start(null, sampleAnswer != null);
        exam.addQuestion(1, "묘사", "Q", sampleAnswer);
        return exam.getQuestions().getFirst();
    }
}
