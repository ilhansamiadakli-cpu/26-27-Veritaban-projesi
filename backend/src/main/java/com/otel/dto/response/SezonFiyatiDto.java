package com.otel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SezonFiyatiDto(
        Integer id,
        Integer odaTipiId,
        String tipAdi,
        String sezonAdi,
        LocalDate baslangicTarihi,
        LocalDate bitisTarihi,
        BigDecimal gecelikFiyat
) {
}
