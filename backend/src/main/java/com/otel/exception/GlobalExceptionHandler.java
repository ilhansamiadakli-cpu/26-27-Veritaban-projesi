package com.otel.exception;

import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.hibernate.JDBCException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final SqlErrorTranslator sqlErrorTranslator;

    public GlobalExceptionHandler(SqlErrorTranslator sqlErrorTranslator) {
        this.sqlErrorTranslator = sqlErrorTranslator;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<AlanHatasi> alanHatalari = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new AlanHatasi(fe.getField(), fe.getDefaultMessage()))
                .toList();
        String alanlar = alanHatalari.stream()
                .map(AlanHatasi::alan)
                .distinct()
                .collect(Collectors.joining(","));
        log.info("event=VALIDATION_FAILED path={} alanlar={}", request.getRequestURI(), alanlar);
        return ResponseEntity.badRequest()
                .body(ApiError.ofValidation(request.getRequestURI(), alanHatalari));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        List<AlanHatasi> alanHatalari = ex.getConstraintViolations().stream()
                .map(v -> new AlanHatasi(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        String alanlar = alanHatalari.stream()
                .map(AlanHatasi::alan)
                .distinct()
                .collect(Collectors.joining(","));
        log.info("event=VALIDATION_FAILED path={} alanlar={}", request.getRequestURI(), alanlar);
        return ResponseEntity.badRequest()
                .body(ApiError.ofValidation(request.getRequestURI(), alanHatalari));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> handleBadPayload(Exception ex, HttpServletRequest request) {
        log.info("event=VALIDATION_FAILED path={} alanlar=body", request.getRequestURI());
        return ResponseEntity.badRequest()
                .body(ApiError.of(ErrorCode.ERR_DOGRULAMA, null, request.getRequestURI()));
    }

    @ExceptionHandler(FieldValidationException.class)
    public ResponseEntity<ApiError> handleFieldValidation(
            FieldValidationException ex, HttpServletRequest request) {
        List<AlanHatasi> alanHatalari = ex.getAlanHatalari();
        String alanlar = alanHatalari.stream()
                .map(AlanHatasi::alan)
                .distinct()
                .collect(Collectors.joining(","));
        log.info("event=VALIDATION_FAILED path={} alanlar={}", request.getRequestURI(), alanlar);
        return ResponseEntity.badRequest()
                .body(ApiError.ofValidation(request.getRequestURI(), alanHatalari));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException ex, HttpServletRequest request) {
        ErrorCode code = ex.getErrorCode();
        return ResponseEntity.status(code.getHttpStatus())
                .body(ApiError.of(code, ex.getDetay(), request.getRequestURI()));
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NotFoundException ex, HttpServletRequest request) {
        return ResponseEntity.status(ErrorCode.ERR_BULUNAMADI.getHttpStatus())
                .body(ApiError.of(ErrorCode.ERR_BULUNAMADI, ex.getDetay(), request.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("event=ACCESS_DENIED path={} user={} rol={}",
                request.getRequestURI(),
                MDC.get("user") != null ? MDC.get("user") : "anon",
                MDC.get("rol") != null ? MDC.get("rol") : "-");
        return ResponseEntity.status(ErrorCode.ERR_YETKISIZ.getHttpStatus())
                .body(ApiError.of(ErrorCode.ERR_YETKISIZ, null, request.getRequestURI()));
    }

    @ExceptionHandler({
            DataAccessException.class,
            JpaSystemException.class,
            PersistenceException.class,
            JDBCException.class
    })
    public ResponseEntity<ApiError> handleDatabase(Exception ex, HttpServletRequest request) {
        Optional<TranslatedError> translated = sqlErrorTranslator.translate(ex);
        if (translated.isPresent()) {
            TranslatedError err = translated.get();
            ErrorCode code = err.errorCode();
            if (err.businessRule()) {
                log.warn("event=DB_RULE_BLOCKED errno={} kod={} path={} detay=\"{}\"",
                        err.errno(), code.name(), request.getRequestURI(), err.detay());
            } else {
                log.warn("event=DB_CONSTRAINT errno={} kod={} path={}",
                        err.errno(), code.name(), request.getRequestURI());
            }
            return ResponseEntity.status(code.getHttpStatus())
                    .body(ApiError.of(code, err.detay(), request.getRequestURI()));
        }
        log.error("event=UNEXPECTED_ERROR path={}", request.getRequestURI(), ex);
        return ResponseEntity.status(ErrorCode.ERR_SUNUCU.getHttpStatus())
                .body(ApiError.of(ErrorCode.ERR_SUNUCU, null, request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("event=UNEXPECTED_ERROR path={}", request.getRequestURI(), ex);
        return ResponseEntity.status(ErrorCode.ERR_SUNUCU.getHttpStatus())
                .body(ApiError.of(ErrorCode.ERR_SUNUCU, null, request.getRequestURI()));
    }
}
