package com.otel.exception;

public class NotFoundException extends RuntimeException {

    private final String detay;

    public NotFoundException(String detay) {
        super(detay);
        this.detay = detay;
    }

    public String getDetay() {
        return detay;
    }
}
