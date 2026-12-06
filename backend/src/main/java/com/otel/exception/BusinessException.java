package com.otel.exception;

public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String detay;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public BusinessException(ErrorCode errorCode, String detay) {
        super(detay != null ? detay : errorCode.getMesaj());
        this.errorCode = errorCode;
        this.detay = detay;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public String getDetay() {
        return detay;
    }
}
