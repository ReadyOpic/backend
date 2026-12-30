package jjs.project.opic.domain.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

// List<Expression> <-> JSON 문자열 (sentence.expressions, sentence.prepositions 컬럼)
@Converter
public class ExpressionListConverter implements AttributeConverter<List<Expression>, String> {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final TypeReference<List<Expression>> LIST_TYPE = new TypeReference<>() {
    };

    @Override
    public String convertToDatabaseColumn(List<Expression> expressions) {
        return expressions == null ? null : JSON_MAPPER.writeValueAsString(expressions);
    }

    @Override
    public List<Expression> convertToEntityAttribute(String json) {
        return json == null ? null : JSON_MAPPER.readValue(json, LIST_TYPE);
    }
}
