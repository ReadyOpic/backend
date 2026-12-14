package jjs.project.opic.service;

import jjs.project.opic.dto.AnswerFeedbackDto;
import jjs.project.opic.dto.AnswerUploadResponse;
import jjs.project.opic.dto.ExamStartResponse;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.UnfinishedExamResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ExamService {

    ExamStartResponse startExam(boolean beginnerMode);

    AnswerUploadResponse submitAnswer(Long sessionId, Long questionId, MultipartFile audio);

    SessionFeedbackResponse completeExam(Long sessionId);

    SessionFeedbackResponse getFeedback(Long sessionId);

    AnswerFeedbackDto getAnswerFeedback(Long answerId);

    UnfinishedExamResponse getUnfinishedExam();

    void deleteUnfinishedExams();
}
