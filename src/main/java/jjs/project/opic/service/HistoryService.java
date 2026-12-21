package jjs.project.opic.service;

import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;

import java.util.List;

public interface HistoryService {

    List<ExamDto.SummaryResponse> getHistory();

    ExamDto.FeedbackResponse getExamDetail(Long examId);

    AnswerDto.AudioFile getAudio(Long answerId);
}
