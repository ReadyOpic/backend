package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.ExamSession;
import jjs.project.opic.domain.enums.SessionStatus;
import jjs.project.opic.dto.AudioFileDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.SessionSummaryDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.ExamSessionRepository;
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

    private final ExamSessionRepository sessionRepository;
    private final AnswerRepository answerRepository;
    private final AudioStorageService audioStorageService;
    private final FeedbackAssembler feedbackAssembler;

    // 마이페이지: 내가 끝낸 회차 목록 (최신순)
    @Transactional(readOnly = true)
    @Override
    public List<SessionSummaryDto> getHistory() {
        return sessionRepository.findByUserIdAndStatusOrderByRoundNoDesc(SecurityUtil.getCurrentMemberId(), SessionStatus.COMPLETED).stream()
                .map(s -> SessionSummaryDto.builder()
                        .sessionId(s.getId())
                        .roundNo(s.getRoundNo())
                        .startedAt(s.getCreatedTime()) // 시작 시간 = 생성 시간
                        .completedAt(s.getCompletedAt())
                        .beginnerMode(s.isBeginnerMode())
                        .topic(s.getTopicLabel())
                        .estimatedLevel(s.getEstimatedLevel())
                        .build())
                .toList();
    }

    // 회차 상세: 문제별 답변과 피드백
    @Transactional(readOnly = true)
    @Override
    public SessionFeedbackResponse getSessionDetail(Long sessionId) {
        ExamSession session = sessionRepository.findWithQuestionsByIdAndUserId(sessionId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("회차가 없습니다: " + sessionId));
        return feedbackAssembler.assemble(session);
    }

    // 듣기: 내 답변의 녹음 파일
    @Transactional(readOnly = true)
    @Override
    public AudioFileDto getAudio(Long answerId) {
        Answer answer = answerRepository.findByIdAndUserId(answerId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
        return new AudioFileDto(audioStorageService.load(answer.getAudioKey()), answer.getContentType());
    }
}
