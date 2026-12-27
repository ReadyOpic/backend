package jjs.project.opic.controller;

import jjs.project.opic.dto.MistakeNoteDto;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import jjs.project.opic.service.MistakeNoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class MistakeNoteController {

    private final MistakeNoteService mistakeNoteService;


    // 오답노트: 아직 외우지 않은 표현 목록, 자주 틀린 순 (type을 비우면 전체)
    @PostMapping("/mistake/list")
    public ResponseEntity<ResponseData<List<MistakeNoteDto.Response>>> findMistakeNotes(@RequestBody MistakeNoteDto.ListRequest mistakeNoteListRequest) {
        List<MistakeNoteDto.Response> mistakeNoteDtoList = mistakeNoteService.getMistakeNotes(mistakeNoteListRequest.getType());
        return ResponseData.toResponseEntity(ResponseCode.READ_MISTAKE_NOTES, mistakeNoteDtoList);
    }

    // 복습 카드를 뒤집었을 때: 복습 횟수 +1
    @PostMapping("/mistake/review")
    public ResponseEntity<ResponseData<Void>> reviewMistakeNote(@RequestBody MistakeNoteDto.IdRequest mistakeNoteIdRequest) {
        mistakeNoteService.reviewMistakeNote(mistakeNoteIdRequest.getMistakeNoteId());
        return ResponseData.toResponseEntity(ResponseCode.REVIEW_MISTAKE_NOTE);
    }

    // 외웠어요 버튼: 목록에서 빠진다 (다음 시험에서 또 틀리면 다시 올라온다)
    @PostMapping("/mistake/memorize")
    public ResponseEntity<ResponseData<Void>> memorizeMistakeNote(@RequestBody MistakeNoteDto.IdRequest mistakeNoteIdRequest) {
        mistakeNoteService.memorizeMistakeNote(mistakeNoteIdRequest.getMistakeNoteId());
        return ResponseData.toResponseEntity(ResponseCode.MEMORIZE_MISTAKE_NOTE);
    }
}
