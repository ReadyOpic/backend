package jjs.project.opic.security.jwt.handler;

import jakarta.servlet.http.HttpServletResponse;
import jjs.project.opic.response.ResponseCode;
import jjs.project.opic.response.ResponseData;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** 시큐리티 필터 단계의 오류(컨트롤러에 닿기 전)도 ResponseData JSON으로 응답한다. */
@Component
@RequiredArgsConstructor
public class SecurityErrorWriter {

    private final ObjectMapper objectMapper;


    public void write(HttpServletResponse response, ResponseCode responseCode) throws IOException {
        response.setStatus(responseCode.getHttpStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ResponseData<Void> body = ResponseData.toErrorResponseEntity(responseCode, null).getBody();
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
