package jjs.project.opic.controller;

import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.SessionSummaryDto;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import jjs.project.opic.service.HistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class HistoryController {

    private final HistoryService historyService;


    /** 마이페이지: 끝난 회차 목록 */
    @GetMapping("/history")
    public ResponseEntity<ResponseData<List<SessionSummaryDto>>> findHistory() {
        List<SessionSummaryDto> sessionSummaryDtoList = historyService.getHistory();
        return ResponseData.toResponseEntity(ResponseCode.READ_HISTORY, sessionSummaryDtoList);
    }

    /** 회차 상세: 문제별 답변과 피드백 */
    @GetMapping("/history/{sessionId}")
    public ResponseEntity<ResponseData<SessionFeedbackResponse>> findSessionDetail(@PathVariable(value = "sessionId") Long sessionId) {
        SessionFeedbackResponse sessionFeedbackResponse = historyService.getSessionDetail(sessionId);
        return ResponseData.toResponseEntity(ResponseCode.READ_SESSION, sessionFeedbackResponse);
    }
}
