package jjs.project.opic.service;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ExamService {

    // topics가 null이거나 비어 있으면 전체/랜덤 (여러 주제가 섞인 실전 구성)
    ExamDto.StartResponse startExam(boolean beginnerMode, List<ExamTopic> topics);

    List<ExamDto.TopicResponse> getTopics();

    AnswerDto.UploadResponse submitAnswer(Long examId, Long questionId, MultipartFile audio);

    ExamDto.FeedbackResponse completeExam(Long examId);

    ExamDto.FeedbackResponse getFeedback(Long examId);

    AnswerDto.FeedbackResponse getAnswerFeedback(Long answerId);

    ExamDto.UnfinishedResponse getUnfinishedExam();

    void deleteUnfinishedExams();
}
