package jjs.project.opic.service;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.AnswerFeedbackDto;
import jjs.project.opic.dto.AnswerUploadResponse;
import jjs.project.opic.dto.ExamStartResponse;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.TopicDto;
import jjs.project.opic.dto.UnfinishedExamResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ExamService {

    /** topics가 null이거나 비어 있으면 전체/랜덤 (여러 주제가 섞인 실전 구성) */
    ExamStartResponse startExam(boolean beginnerMode, List<ExamTopic> topics);

    List<TopicDto> getTopics();

    AnswerUploadResponse submitAnswer(Long sessionId, Long questionId, MultipartFile audio);

    SessionFeedbackResponse completeExam(Long sessionId);

    SessionFeedbackResponse getFeedback(Long sessionId);

    AnswerFeedbackDto getAnswerFeedback(Long answerId);

    UnfinishedExamResponse getUnfinishedExam();

    void deleteUnfinishedExams();
}
