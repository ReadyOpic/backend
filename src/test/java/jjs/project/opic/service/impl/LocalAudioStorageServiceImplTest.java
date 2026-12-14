package jjs.project.opic.service.impl;

import jjs.project.opic.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 로컬 녹음 저장소: 저장 · 읽기 · 삭제와 폴더 밖 접근 차단 */
class LocalAudioStorageServiceImplTest {

    @TempDir Path root;
    LocalAudioStorageServiceImpl storage;

    @BeforeEach
    void setUp() {
        storage = new LocalAudioStorageServiceImpl(root.toString());
    }

    @Test
    void 저장하고_읽고_지운다() throws Exception {
        String key = storage.store(new byte[]{1, 2, 3}, "sessions/1/q01-a.wav");

        assertThat(key).isEqualTo("sessions/1/q01-a.wav");
        assertThat(Files.exists(root.resolve("sessions/1/q01-a.wav"))).isTrue();
        assertThat(storage.readBytes(key)).containsExactly(1, 2, 3);
        assertThat(storage.load(key).exists()).isTrue();

        storage.delete(key);
        assertThat(Files.exists(root.resolve(key))).isFalse();
    }

    @Test
    void 없는_파일은_NotFound() {
        assertThatThrownBy(() -> storage.readBytes("nope.wav")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> storage.load("nope.wav")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void 없는_파일_삭제는_조용히_넘어간다() {
        storage.delete("nope.wav");
    }

    @Test
    void 저장소_폴더_밖을_가리키는_키는_막는다() {
        assertThatThrownBy(() -> storage.store(new byte[]{1}, "../escape.wav"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.readBytes("sessions/../../escape.wav"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Files.exists(root.getParent().resolve("escape.wav"))).isFalse();
    }
}
