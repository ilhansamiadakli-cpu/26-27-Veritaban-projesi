package com.otel.dto.response;

import com.otel.entity.enums.OdaDurum;
import com.otel.entity.enums.OdemeTuru;
import java.math.BigDecimal;

public record CheckoutDto(
        Integer konaklamaId,
        Integer odemeId,
        BigDecimal tutar,
        OdemeTuru odemeTuru,
        OdaDurum odaDurumu
) {
}
