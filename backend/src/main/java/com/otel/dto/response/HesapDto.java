package com.otel.dto.response;

import java.math.BigDecimal;

public record HesapDto(
        Integer konaklamaId,
        BigDecimal odaTutari,
        BigDecimal hizmetTutari,
        BigDecimal toplam,
        BigDecimal odenen,
        BigDecimal kalan
) {
}
