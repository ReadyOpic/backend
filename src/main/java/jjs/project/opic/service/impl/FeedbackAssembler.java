package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.ExamSession;
import jjs.project.opic.domain.Question;
import jjs.project.opic.dto.AnswerFeedbackDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.repository.AnswerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// 회차 엔티티 -> 피드백 응답 DTO 변환 (피드백 화면, 마이페이지 공용)
// 지연 로딩(questions)을 읽으므로 트랜잭션 안에서 호출해야 함
@Component
@RequiredArgsConstructor
class FeedbackAssembler {

    private final AnswerRepository answerRepository;

    SessionFeedbackResponse assemble(ExamSession session) {
        Map<Long, Answer> answersByQuestion = answerRepository.findAllBySessionId(session.getId()).stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), Function.identity()));

        List<AnswerFeedbackDto> answers = session.getQuestions().stream()
                .map(q -> toDto(q, answersByQuestion.get(q.getId())))
                .toList();

        return SessionFeedbackResponse.builder()
                .sessionId(session.getId())
                .roundNo(session.getRoundNo())
                .startedAt(session.getCreatedTime()) // 시작 시간 = 생성 시간
                .completedAt(session.getCompletedAt())
                .beginnerMode(session.isBeginnerMode())
                .topic(session.getTopicLabel())
                .estimatedLevel(session.getEstimatedLevel())
                .overallFeedback(session.getOverallFeedback())
                .answers(answers)
                .build();
    }

    // 답변 1개 -> 문제별 피드백 DTO (시험 중 "문제마다 피드백"용)
    AnswerFeedbackDto assemble(Answer answer) {
        return toDto(answer.getQuestion(), answer);
    }

    // 문제 + 답변 -> 문제별 피드백 DTO
    private AnswerFeedbackDto toDto(Question q, Answer a) {
        AnswerFeedbackDto.AnswerFeedbackDtoBuilder builder = AnswerFeedbackDto.builder()
                .questionId(q.getId())
                .orderNo(q.getOrderNo())
                .questionType(q.getType())
                .question(q.getContent())
                .sampleAnswer(q.getSampleAnswer());
        if (a == null) {
            return builder.build(); // 답하지 않은 문제: 답변 값은 null
        }
        return builder
                .answerId(a.getId())
                .status(a.getStatus())
                .transcript(a.getTranscript())
                .grammarFeedback(a.getGrammarFeedback())
                .deliveryFeedback(a.getDeliveryFeedback())
                .pauseFeedback(a.getPauseFeedback())
                .improvedAnswer(a.getImprovedAnswer())
                .score(a.getScore())
                .build();
    }
}
