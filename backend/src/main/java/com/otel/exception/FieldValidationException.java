package com.otel.exception;

import java.util.List;

public class FieldValidationException extends RuntimeException {

    private final List<AlanHatasi> alanHatalari;

    public FieldValidationException(String alan, String mesaj) {
        this(List.of(new AlanHatasi(alan, mesaj)));
    }

    public FieldValidationException(List<AlanHatasi> alanHatalari) {
        super(ErrorCode.ERR_DOGRULAMA.getMesaj());
        this.alanHatalari = List.copyOf(alanHatalari);
    }

    public List<AlanHatasi> getAlanHatalari() {
        return alanHatalari;
    }
}
