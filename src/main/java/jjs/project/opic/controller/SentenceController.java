package jjs.project.opic.controller;

import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.SentenceDto;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import jjs.project.opic.service.SentenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SentenceController {

    private final SentenceService sentenceService;


    // 문장연습을 켜고 시작 버튼: 고른 주제의 예문 5개
    @PostMapping("/sentences")
    public ResponseEntity<ResponseData<List<SentenceDto.Response>>> startPractice(@RequestBody SentenceDto.StartRequest sentenceStartRequest) {
        List<SentenceDto.Response> sentenceDtoList = sentenceService.startPractice(sentenceStartRequest.isBeginnerMode(), sentenceStartRequest.getTopics());
        return ResponseData.toResponseEntity(ResponseCode.CREATED_SENTENCES, sentenceDtoList);
    }

    // 피드백 버튼: 녹음의 단어별 피드백 (sentenceId와, 조각을 맞춘 영어 문장 english는 multipart 폼 필드로 받는다)
    @PostMapping(value = "/sentences/feedback", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResponseData<SentenceDto.FeedbackResponse>> analyzeRecording(
            @RequestParam(value = "sentenceId") Long sentenceId,
            @RequestParam(value = "english") String english,
            @RequestParam(value = "audio") MultipartFile audio) {

        SentenceDto.FeedbackResponse sentenceFeedbackResponse = sentenceService.analyzeRecording(sentenceId, english, audio);
        return ResponseData.toResponseEntity(ResponseCode.READ_SENTENCE_FEEDBACK, sentenceFeedbackResponse);
    }

    // 마이페이지: 피드백을 받은 문장 연습 목록
    @GetMapping("/sentences/history")
    public ResponseEntity<ResponseData<List<SentenceDto.PracticeSummaryResponse>>> findPractices() {
        List<SentenceDto.PracticeSummaryResponse> practiceSummaryDtoList = sentenceService.getPractices();
        return ResponseData.toResponseEntity(ResponseCode.READ_SENTENCE_PRACTICES, practiceSummaryDtoList);
    }

    // 문장 연습 상세: 예문 5개와 피드백
    @PostMapping("/sentences/detail")
    public ResponseEntity<ResponseData<SentenceDto.PracticeDetailResponse>> findPracticeDetail(@RequestBody SentenceDto.PracticeIdRequest practiceIdRequest) {
        SentenceDto.PracticeDetailResponse practiceDetailResponse = sentenceService.getPracticeDetail(practiceIdRequest.getPracticeId());
        return ResponseData.toResponseEntity(ResponseCode.READ_SENTENCE_PRACTICE, practiceDetailResponse);
    }

    // 듣기 버튼: 저장된 녹음 파일 자체를 돌려준다 (오디오 바이너리라서 ResponseData로 감싸지 않는다)
    @PostMapping("/sentences/audio")
    public ResponseEntity<Resource> findAudio(@RequestBody SentenceDto.IdRequest sentenceIdRequest) {
        AnswerDto.AudioFile audioFileDto = sentenceService.getAudio(sentenceIdRequest.getSentenceId());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(audioFileDto.getContentType()))
                .body(audioFileDto.getResource());
    }
}
