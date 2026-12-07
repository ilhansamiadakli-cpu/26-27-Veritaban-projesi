package com.otel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record GecmisKonaklamaDto(
        Integer konaklamaId,
        Integer rezervasyonId,
        String odaNo,
        String tipAdi,
        LocalDate girisTarihi,
        LocalDate cikisTarihi,
        LocalDateTime girisZamani,
        LocalDateTime cikisZamani,
        BigDecimal odaTutari,
        BigDecimal hizmetTutari,
        BigDecimal odenenTutar
) {
}
