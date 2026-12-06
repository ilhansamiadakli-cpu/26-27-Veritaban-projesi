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
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(RestAccessDeniedHandler.class);

    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        log.warn("event=ACCESS_DENIED path={} user={} rol={}",
                request.getRequestURI(),
                MDC.get("user") != null ? MDC.get("user") : "anon",
                MDC.get("rol") != null ? MDC.get("rol") : "-");

        ApiError body = ApiError.of(ErrorCode.ERR_YETKISIZ, null, request.getRequestURI());
        response.setStatus(ErrorCode.ERR_YETKISIZ.getHttpStatus().value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
