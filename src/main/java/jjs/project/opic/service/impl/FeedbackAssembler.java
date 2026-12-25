package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.Question;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;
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

    ExamDto.FeedbackResponse assemble(Exam exam) {
        Map<Long, Answer> answersByQuestion = answerRepository.findAllByExamId(exam.getId()).stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), Function.identity()));

        List<AnswerDto.FeedbackResponse> answers = exam.getQuestions().stream()
                .map(q -> toDto(q, answersByQuestion.get(q.getId())))
                .toList();

        return ExamDto.FeedbackResponse.builder()
                .examId(exam.getId())
                .roundNumber(exam.getRoundNumber())
                .startedTime(exam.getCreatedTime()) // 시작 시간 = 생성 시간
                .completedTime(exam.getCompletedTime())
                .beginnerMode(exam.isBeginnerMode())
                .topic(exam.getTopicLabel())
                .estimatedLevel(exam.getEstimatedLevel())
                .overallFeedback(exam.getOverallFeedback())
                .answers(answers)
                .build();
    }

    // 답변 1개 -> 문제별 피드백 DTO (시험 중 "문제마다 피드백"용)
    AnswerDto.FeedbackResponse assemble(Answer answer) {
        return toDto(answer.getQuestion(), answer);
    }

    // 문제 + 답변 -> 문제별 피드백 DTO
    private AnswerDto.FeedbackResponse toDto(Question q, Answer a) {
        AnswerDto.FeedbackResponse.FeedbackResponseBuilder builder = AnswerDto.FeedbackResponse.builder()
                .questionId(q.getId())
                .orderNumber(q.getOrderNumber())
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
                .highlights(toHighlights(a))
                .score(a.getScore())
                .build();
    }

    // 이 기능 전에 분석한 답변은 highlights가 null
    private static List<AnswerDto.HighlightResponse> toHighlights(Answer a) {
        if (a.getHighlights() == null) {
            return List.of();
        }
        return a.getHighlights().stream().map(AnswerDto.HighlightResponse::from).toList();
    }
}
