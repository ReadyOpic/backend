package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.enums.AnswerStatus;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnswerAnalysisServiceImpl implements AnswerAnalysisService {

    private final AnswerRepository answerRepository;
    private final AudioStorageService audioStorageService;
    private final GeminiService geminiService;
    private final TransactionTemplate tx;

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
        // 읽기 + 저장은 짧은 트랜잭션으로 묶어 행을 잠근다. 안 그러면 그 사이 다시 녹음한 내용을 옛 값으로 덮어쓸 수 있다.
        Answer answer = tx.execute(status -> {
            Answer found = answerRepository.findWithQuestionById(answerId)
                    .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
            found.startAnalysis();
            answerRepository.save(found);
            return found;
        });
        String audioKey = answer.getAudioKey();

        try {
            byte[] audio = audioStorageService.readBytes(audioKey);
            GeminiDto.AnswerAnalysis result = geminiService.analyzeAnswer(
                    answer.getQuestion().getContent(), answer.getQuestion().getSampleAnswer(),
                    audio, answer.getContentType());
            List<Highlight> highlights = HighlightLocator.locate(result.getTranscript(), result.getIssues());

            updateIfSameAudio(answerId, audioKey, latest -> latest.applyAnalysis(result.getTranscript(),
                    result.getGrammarFeedback(), result.getDeliveryFeedback(), result.getPauseFeedback(),
                    result.getImprovedAnswer(), highlights, result.getScore()));
        } catch (RuntimeException e) {
            log.error("Answer {} analysis failed", answerId, e);
            updateIfSameAudio(answerId, audioKey, latest -> latest.failAnalysis(e.getMessage()));
        }
    }

    // 분석은 메모리의 대기열에서 돌아서 서버를 끄면 사라진다. 그대로 두면 영원히 "분석 중"으로 남는다.
    @Transactional
    @Override
    public void failInterruptedAnalyses() {
        int count = answerRepository.failAllByStatusIn(EnumSet.of(AnswerStatus.UPLOADED, AnswerStatus.ANALYZING),
                "서버가 다시 시작되어 분석이 중단되었습니다.");
        if (count > 0) {
            log.warn("중단된 분석 {}개를 실패로 바꿨습니다.", count);
        }
    }

    // ========== 유틸성 메소드 ========== //

    // DB에서 다시 읽어, 분석을 시작할 때와 같은 녹음일 때만 결과를 저장한다.
    // 분석 중에 다시 녹음했거나(새 녹음의 분석을 기다림) 새로 하기로 지워졌으면 이 결과는 버린다.
    private void updateIfSameAudio(Long answerId, String audioKey, Consumer<Answer> update) {
        tx.executeWithoutResult(status -> answerRepository.findWithQuestionById(answerId)
                .filter(latest -> audioKey.equals(latest.getAudioKey()))
                .ifPresent(latest -> {
                    update.accept(latest);
                    answerRepository.save(latest);
                }));
    }
}
