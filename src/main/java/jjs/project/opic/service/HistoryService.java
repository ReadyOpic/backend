package jjs.project.opic.service;

import jjs.project.opic.dto.AudioFileDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.SessionSummaryDto;

import java.util.List;

public interface HistoryService {

    List<SessionSummaryDto> getHistory();

    SessionFeedbackResponse getSessionDetail(Long sessionId);

    AudioFileDto getAudio(Long answerId);
}
