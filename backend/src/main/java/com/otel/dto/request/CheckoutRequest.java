package com.otel.dto.request;

import com.otel.entity.enums.OdemeTuru;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CheckoutRequest(
        @NotNull(message = "Ödeme tutarı zorunludur.")
        @DecimalMin(value = "0.01", message = "Ödeme tutarı sıfırdan büyük olmalıdır.")
        @Digits(integer = 8, fraction = 2, message = "Ödeme tutarı en fazla 2 ondalık basamak içerebilir.")
        BigDecimal tutar,

        @NotNull(message = "Ödeme türü zorunludur.")
        OdemeTuru odemeTuru
) {
}
