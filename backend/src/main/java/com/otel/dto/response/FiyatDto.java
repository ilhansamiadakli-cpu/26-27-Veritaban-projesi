package com.otel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FiyatDto(
        Integer odaId,
        LocalDate giris,
        LocalDate cikis,
        Integer geceSayisi,
        BigDecimal toplamTutar
) {
}
