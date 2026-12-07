package com.otel.dto.response;

import java.math.BigDecimal;

public record EkHizmetDto(
        Integer id,
        String hizmetAdi,
        BigDecimal birimFiyat
) {
}
