package jjs.project.opic.controller;

import jjs.project.opic.dto.ExamDto;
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


    // 마이페이지: 끝난 회차 목록
    @GetMapping("/history")
    public ResponseEntity<ResponseData<List<ExamDto.SummaryResponse>>> findHistory() {
        List<ExamDto.SummaryResponse> examSummaryDtoList = historyService.getHistory();
        return ResponseData.toResponseEntity(ResponseCode.READ_HISTORY, examSummaryDtoList);
    }

    // 회차 상세: 문제별 답변과 피드백
    @GetMapping("/history/{examId}")
    public ResponseEntity<ResponseData<ExamDto.FeedbackResponse>> findExamDetail(@PathVariable(value = "examId") Long examId) {
        ExamDto.FeedbackResponse examFeedbackResponse = historyService.getExamDetail(examId);
        return ResponseData.toResponseEntity(ResponseCode.READ_EXAM, examFeedbackResponse);
    }
}
