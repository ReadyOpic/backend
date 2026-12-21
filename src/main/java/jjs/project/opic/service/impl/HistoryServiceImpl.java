package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.enums.Status;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.ExamRepository;
import jjs.project.opic.service.AudioStorageService;
import jjs.project.opic.service.HistoryService;
import jjs.project.opic.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HistoryServiceImpl implements HistoryService {

    private final ExamRepository examRepository;
    private final AnswerRepository answerRepository;
    private final AudioStorageService audioStorageService;
    private final FeedbackAssembler feedbackAssembler;

    // 마이페이지: 내가 끝낸 회차 목록 (최신순)
    @Transactional(readOnly = true)
    @Override
    public List<ExamDto.SummaryResponse> getHistory() {
        Long userId = SecurityUtil.getCurrentMemberId();
        return examRepository.findByUserIdAndStatusOrderByRoundNumberDesc(userId, Status.COMPLETED).stream()
                .map(exam -> ExamDto.SummaryResponse.builder()
                        .examId(exam.getId())
                        .roundNumber(exam.getRoundNumber())
                        .startedTime(exam.getCreatedTime()) // 시작 시간 = 생성 시간
                        .completedTime(exam.getCompletedTime())
                        .beginnerMode(exam.isBeginnerMode())
                        .topic(exam.getTopicLabel())
                        .estimatedLevel(exam.getEstimatedLevel())
                        .build())
                .toList();
    }

    // 회차 상세: 문제별 답변과 피드백
    @Transactional(readOnly = true)
    @Override
    public ExamDto.FeedbackResponse getExamDetail(Long examId) {
        Exam exam = examRepository.findWithQuestionsByIdAndUserId(examId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("회차가 없습니다: " + examId));
        return feedbackAssembler.assemble(exam);
    }

    // 듣기: 내 답변의 녹음 파일
    @Transactional(readOnly = true)
    @Override
    public AnswerDto.AudioFile getAudio(Long answerId) {
        Answer answer = answerRepository.findByIdAndUserId(answerId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
        return new AnswerDto.AudioFile(audioStorageService.load(answer.getAudioKey()), answer.getContentType());
    }
}
