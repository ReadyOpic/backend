package jjs.project.opic.domain.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

// List<Highlight> <-> JSON 문자열 (answer.highlights 컬럼)
@Converter
public class HighlightListConverter implements AttributeConverter<List<Highlight>, String> {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final TypeReference<List<Highlight>> LIST_TYPE = new TypeReference<>() {
    };

    @Override
    public String convertToDatabaseColumn(List<Highlight> highlights) {
        return highlights == null ? null : JSON_MAPPER.writeValueAsString(highlights);
    }

    @Override
    public List<Highlight> convertToEntityAttribute(String json) {
        return json == null ? null : JSON_MAPPER.readValue(json, LIST_TYPE);
    }
}
