package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.service.AnswerAnalysisService;
import jjs.project.opic.service.AudioStorageService;
import jjs.project.opic.service.GeminiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnswerAnalysisServiceImpl implements AnswerAnalysisService {

    private final AnswerRepository answerRepository;
    private final AudioStorageService audioStorageService;
    private final GeminiService geminiService;

    // 백그라운드 스레드(analysisExecutor)에서 분석 실행
    @Async("analysisExecutor")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void analyzeAsync(Long answerId) {
        analyze(answerId);
    }

    // 답변 분석: 녹음을 Gemini에 보내 받아쓰기, 피드백, 점수를 저장
    // NOT_SUPPORTED: Gemini 호출이 오래 걸려 트랜잭션으로 묶지 않음 (save()마다 바로 DB에 반영)
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void analyze(Long answerId) {
        Answer answer = answerRepository.findWithQuestionById(answerId)
                .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
        String audioKey = answer.getAudioKey();
        answer.startAnalysis();
        answerRepository.save(answer);

        try {
            byte[] audio = audioStorageService.readBytes(audioKey);
            GeminiDto.AnswerAnalysis result = geminiService.analyzeAnswer(
                    answer.getQuestion().getContent(), answer.getQuestion().getSampleAnswer(),
                    audio, answer.getContentType());

            Answer latest = reload(answerId);
            if (!audioKey.equals(latest.getAudioKey())) {
                return;  // 분석 중에 다시 녹음됨: 이 결과는 버리고 새 녹음의 분석을 기다림
            }
            latest.applyAnalysis(result.getTranscript(), result.getGrammarFeedback(), result.getDeliveryFeedback(),
                    result.getPauseFeedback(), result.getImprovedAnswer(), result.getScore());
            answerRepository.save(latest);
        } catch (RuntimeException e) {
            log.error("Answer {} analysis failed", answerId, e);
            Answer latest = reload(answerId);
            if (audioKey.equals(latest.getAudioKey())) {
                latest.failAnalysis(e.getMessage());
                answerRepository.save(latest);
            }
        }
    }

    // ========== 유틸성 메소드 ========== //

    // 다른 요청이 바꿨을 수 있어서 DB에서 다시 읽음
    private Answer reload(Long answerId) {
        return answerRepository.findWithQuestionById(answerId)
                .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
    }
}
