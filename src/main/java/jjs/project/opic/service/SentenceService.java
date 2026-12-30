package jjs.project.opic.service;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.SentenceDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SentenceService {
    List<SentenceDto.Response> startPractice(boolean beginnerMode, List<ExamTopic> topics);
    SentenceDto.FeedbackResponse analyzeRecording(Long sentenceId, String english, MultipartFile audio);
    List<SentenceDto.PracticeSummaryResponse> getPractices();
    SentenceDto.PracticeDetailResponse getPracticeDetail(Long practiceId);
    AnswerDto.AudioFile getAudio(Long sentenceId);
}
