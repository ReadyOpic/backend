package jjs.project.opic.controller;

import jjs.project.opic.dto.AudioFileDto;
import jjs.project.opic.service.HistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AudioController {

    private final HistoryService historyService;


    /**
     * 듣기 버튼: 저장된 녹음 파일 자체를 돌려준다.
     * 오디오 바이너리라서 ResponseData로 감싸지 않는다. (실패 시에는 ResponseData 형태의 JSON 오류가 간다)
     */
    @GetMapping("/audio/{answerId}")
    public ResponseEntity<Resource> findAudio(@PathVariable(value = "answerId") Long answerId) {
        AudioFileDto audioFileDto = historyService.getAudio(answerId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(audioFileDto.getContentType()))
                .body(audioFileDto.getResource());
    }
}
