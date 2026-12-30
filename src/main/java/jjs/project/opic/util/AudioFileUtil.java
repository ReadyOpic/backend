package jjs.project.opic.util;

import jjs.project.opic.exception.BadRequestException;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;

// 업로드된 녹음 파일 확인 (시험 답변, 문장 연습 공용)
public class AudioFileUtil {

    private static final int CONTENT_TYPE_MAX_LENGTH = 100;

    private AudioFileUtil() {
    }

    // 녹음 파일의 오디오 타입 (예: audio/wav). 비어 있거나 오디오가 아니면 400
    public static String getAudioType(MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            throw new BadRequestException("녹음 파일이 비어 있습니다.");
        }
        String contentType = normalizeContentType(audio.getContentType());
        if (!isAudioType(contentType)) {
            throw new BadRequestException("오디오 파일만 업로드할 수 있습니다: " + contentType);
        }
        return contentType;
    }

    public static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // 오디오 타입에 맞는 파일 확장자
    public static String getExtension(String contentType) {
        return switch (contentType) {
            case "audio/wav", "audio/x-wav", "audio/wave" -> ".wav";
            case "audio/webm" -> ".webm";
            case "audio/ogg" -> ".ogg";
            case "audio/mpeg", "audio/mp3" -> ".mp3";
            case "audio/mp4", "audio/aac" -> ".m4a";
            default -> ".bin";
        };
    }

    // "Audio/WebM; codecs=opus" -> "audio/webm"
    private static String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "application/octet-stream";
        }
        int semicolon = contentType.indexOf(';');
        return (semicolon >= 0 ? contentType.substring(0, semicolon) : contentType).trim().toLowerCase();
    }

    // 듣기 응답의 Content-Type으로 그대로 쓰므로 형식이 맞는지도 확인
    private static boolean isAudioType(String contentType) {
        try {
            return contentType.length() <= CONTENT_TYPE_MAX_LENGTH
                    && "audio".equals(MediaType.parseMediaType(contentType).getType());
        } catch (InvalidMediaTypeException e) {
            return false;
        }
    }
}
