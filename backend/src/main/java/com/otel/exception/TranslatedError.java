package com.otel.exception;

public record TranslatedError(ErrorCode errorCode, String detay, int errno, boolean businessRule) {
}
