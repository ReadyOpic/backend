package jjs.project.opic.service.impl;

import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.service.AudioStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

// 녹음 파일을 내 PC 폴더(storage.local.path)에 저장. 파일 작업이라 DB 트랜잭션이 필요 없어 NOT_SUPPORTED.
@Service
public class LocalAudioStorageServiceImpl implements AudioStorageService {

    private final Path root;

    public LocalAudioStorageServiceImpl(@Value("${storage.local.path}") String rootPath) {
        this.root = Path.of(rootPath).toAbsolutePath().normalize();
    }

    // 파일 저장
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public String store(byte[] data, String key) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
            return key;
        } catch (IOException e) {
            throw new UncheckedIOException("음성 파일 저장 실패: " + key, e);
        }
    }

    // 파일 읽기 (Gemini로 보낼 때)
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public byte[] readBytes(String key) {
        try {
            return Files.readAllBytes(existing(key));
        } catch (IOException e) {
            throw new UncheckedIOException("음성 파일 읽기 실패: " + key, e);
        }
    }

    // 파일 그대로 응답 (듣기)
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public Resource load(String key) {
        return new FileSystemResource(existing(key));
    }

    // 파일 삭제 (다시 녹음했을 때 이전 파일)
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("음성 파일 삭제 실패: " + key, e);
        }
    }

    // ========== 유틸성 메소드 ========== //

    // 파일이 없으면 404
    private Path existing(String key) {
        Path path = resolve(key);
        if (!Files.exists(path)) {
            throw new NotFoundException("음성 파일이 없습니다: " + key);
        }
        return path;
    }

    // "../" 같은 경로로 저장 폴더 밖 파일에 접근하지 못하게 막음
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("잘못된 저장소 키: " + key);
        }
        return path;
    }
}
