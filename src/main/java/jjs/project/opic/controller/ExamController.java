package jjs.project.opic.controller;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import jjs.project.opic.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ExamController {

    private final ExamService examService;


    // 시작 버튼: 새 회차 + 문제 10개 (초보자 모드면 예시 답안도 함께)
    @PostMapping("/exams")
    public ResponseEntity<ResponseData<ExamDto.StartResponse>> startExam(@RequestBody(required = false) ExamDto.StartRequest examStartRequest) {
        boolean beginnerMode = examStartRequest != null && examStartRequest.isBeginnerMode();
        List<ExamTopic> topics = examStartRequest == null ? null : examStartRequest.getTopics();
        ExamDto.StartResponse examStartResponse = examService.startExam(beginnerMode, topics);
        return ResponseData.toResponseEntity(ResponseCode.CREATED_EXAM, examStartResponse);
    }

    // 시작 화면의 주제 선택지 (주제별 연습 모드)
    @GetMapping("/exams/topics")
    public ResponseEntity<ResponseData<List<ExamDto.TopicResponse>>> findTopics() {
        List<ExamDto.TopicResponse> topicDtoList = examService.getTopics();
        return ResponseData.toResponseEntity(ResponseCode.READ_TOPICS, topicDtoList);
    }

    // 시작 버튼을 누르면 먼저 호출: 중간에 나온 회차가 있으면 이어서 풀 정보를, 없으면 data를 null로 준다
    @GetMapping("/exams/unfinished")
    public ResponseEntity<ResponseData<ExamDto.UnfinishedResponse>> findUnfinishedExam() {
        ExamDto.UnfinishedResponse unfinishedExamResponse = examService.getUnfinishedExam();
        return ResponseData.toResponseEntity(ResponseCode.READ_UNFINISHED_EXAM, unfinishedExamResponse);
    }

    // 이어하기 모달에서 "새로 하기": 끝내지 않은 회차를 문제, 답변, 녹음 파일까지 모두 지운다
    @DeleteMapping("/exams/unfinished")
    public ResponseEntity<ResponseData<Void>> deleteUnfinishedExams() {
        examService.deleteUnfinishedExams();
        return ResponseData.toResponseEntity(ResponseCode.DELETE_UNFINISHED_EXAM);
    }

    // Next 버튼: 녹음 업로드 + 백그라운드 분석 시작 (examId, questionId는 multipart 폼 필드로 받는다)
    @PostMapping(value = "/exams/answer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResponseData<AnswerDto.UploadResponse>> submitAnswer(
            @RequestParam(value = "examId") Long examId,
            @RequestParam(value = "questionId") Long questionId,
            @RequestParam(value = "audio") MultipartFile audio) {

        AnswerDto.UploadResponse answerUploadResponse = examService.submitAnswer(examId, questionId, audio);
        return ResponseData.toResponseEntity(ResponseCode.ACCEPTED_ANSWER, answerUploadResponse);
    }

    // 문제마다 피드백: 답변 1개의 분석 결과 (status가 UPLOADED/ANALYZING이면 아직 분석 중)
    @PostMapping("/exams/answer/feedback")
    public ResponseEntity<ResponseData<AnswerDto.FeedbackResponse>> findAnswerFeedback(@RequestBody AnswerDto.IdRequest answerIdRequest) {
        AnswerDto.FeedbackResponse answerFeedbackDto = examService.getAnswerFeedback(answerIdRequest.getAnswerId());
        return ResponseData.toResponseEntity(ResponseCode.READ_ANSWER_FEEDBACK, answerFeedbackDto);
    }

    // 10번째 Next 후: 남은 분석을 기다리고 종합 피드백 생성
    @PostMapping("/exams/complete")
    public ResponseEntity<ResponseData<ExamDto.FeedbackResponse>> completeExam(@RequestBody ExamDto.IdRequest examIdRequest) {
        ExamDto.FeedbackResponse examFeedbackResponse = examService.completeExam(examIdRequest.getExamId());
        return ResponseData.toResponseEntity(ResponseCode.COMPLETE_EXAM, examFeedbackResponse);
    }

    @GetMapping("/exams/{examId}/feedback")
    public ResponseEntity<ResponseData<ExamDto.FeedbackResponse>> findFeedback(@PathVariable(value = "examId") Long examId) {
        ExamDto.FeedbackResponse examFeedbackResponse = examService.getFeedback(examId);
        return ResponseData.toResponseEntity(ResponseCode.READ_FEEDBACK, examFeedbackResponse);
    }
}
