package jjs.project.opic.domain.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

// List<WordResult> <-> JSON 문자열 (sentence.words 컬럼)
@Converter
public class WordResultListConverter implements AttributeConverter<List<WordResult>, String> {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final TypeReference<List<WordResult>> LIST_TYPE = new TypeReference<>() {
    };

    @Override
    public String convertToDatabaseColumn(List<WordResult> words) {
        return words == null ? null : JSON_MAPPER.writeValueAsString(words);
    }

    @Override
    public List<WordResult> convertToEntityAttribute(String json) {
        return json == null ? null : JSON_MAPPER.readValue(json, LIST_TYPE);
    }
}
