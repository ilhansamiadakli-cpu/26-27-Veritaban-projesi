package com.otel.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.otel.exception.ApiError;
import com.otel.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

@Component
public class RestAuthEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(RestAuthEntryPoint.class);

    private final ObjectMapper objectMapper;

    public RestAuthEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        Object reasonAttr = request.getAttribute(JwtAuthFilter.REJECT_REASON_ATTR);
        String sebep = reasonAttr != null ? reasonAttr.toString() : "YOK";
        log.warn("event=JWT_REJECTED path={} sebep={}", request.getRequestURI(), sebep);

        ApiError body = ApiError.of(ErrorCode.ERR_KIMLIK, null, request.getRequestURI());
        response.setStatus(ErrorCode.ERR_KIMLIK.getHttpStatus().value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
