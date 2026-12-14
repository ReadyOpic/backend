package jjs.project.opic.service;

import org.springframework.core.io.Resource;

/** 음성 파일 저장소. 지금은 로컬 디스크, 배포 때 S3 구현체로 교체한다. */
public interface AudioStorageService {

    /** 파일을 저장하고 저장소 키를 돌려준다. */
    String store(byte[] data, String key);

    byte[] readBytes(String key);

    Resource load(String key);

    void delete(String key);
}
