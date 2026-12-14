package jjs.project.opic.dto;

import lombok.Getter;
import org.springframework.core.io.Resource;

@Getter
public class AudioFileDto {

    private final Resource resource;
    private final String contentType;

    public AudioFileDto(Resource resource, String contentType) {
        this.resource = resource;
        this.contentType = contentType;
    }
}
