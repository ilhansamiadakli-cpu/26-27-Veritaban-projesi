package com.otel.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record EkHizmetRequest(
        @NotBlank(message = "Hizmet adı zorunludur.")
        @Size(min = 2, max = 50, message = "Hizmet adı 2–50 karakter olmalıdır.")
        String hizmetAdi,

        @NotNull(message = "Birim fiyat zorunludur.")
        @DecimalMin(value = "0.01", message = "Birim fiyat sıfırdan büyük olmalıdır.")
        @Digits(integer = 8, fraction = 2, message = "Birim fiyat en fazla 2 ondalık basamak içerebilir.")
        BigDecimal birimFiyat
) {
}
