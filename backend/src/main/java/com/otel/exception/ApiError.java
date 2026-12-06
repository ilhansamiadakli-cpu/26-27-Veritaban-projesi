package com.otel.exception;

import java.time.LocalDateTime;
import java.util.List;

public record ApiError(
        LocalDateTime timestamp,
        int status,
        String kod,
        String mesaj,
        String detay,
        String path,
        List<AlanHatasi> alanHatalari
) {
    public static ApiError of(ErrorCode errorCode, String detay, String path) {
        return new ApiError(
                LocalDateTime.now(),
                errorCode.getHttpStatus().value(),
                errorCode.name(),
                errorCode.getMesaj(),
                detay,
                path,
                List.of()
        );
    }

    public static ApiError ofValidation(String path, List<AlanHatasi> alanHatalari) {
        return new ApiError(
                LocalDateTime.now(),
                ErrorCode.ERR_DOGRULAMA.getHttpStatus().value(),
                ErrorCode.ERR_DOGRULAMA.name(),
                ErrorCode.ERR_DOGRULAMA.getMesaj(),
                null,
                path,
                alanHatalari
        );
    }
}
