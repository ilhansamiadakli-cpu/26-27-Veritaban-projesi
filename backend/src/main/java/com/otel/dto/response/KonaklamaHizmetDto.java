package com.otel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record KonaklamaHizmetDto(
        Integer id,
        Integer konaklamaId,
        Integer ekHizmetId,
        String hizmetAdi,
        Integer adet,
        BigDecimal birimFiyat,
        BigDecimal tutar,
        LocalDateTime tarih
) {
}
