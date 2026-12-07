package com.otel.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record OdaTipiRequest(
        @NotBlank(message = "Oda tipi adı zorunludur.")
        @Size(min = 2, max = 30, message = "Oda tipi adı 2–30 karakter olmalıdır.")
        String tipAdi,

        @NotNull(message = "Kapasite zorunludur.")
        @Min(value = 1, message = "Kapasite en az 1 olmalıdır.")
        @Max(value = 10, message = "Kapasite en fazla 10 olabilir.")
        Integer kapasite,

        @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir.")
        String aciklama,

        @NotNull(message = "Temel fiyat zorunludur.")
        @DecimalMin(value = "0.01", message = "Temel fiyat sıfırdan büyük olmalıdır.")
        @Digits(integer = 8, fraction = 2, message = "Temel fiyat en fazla 2 ondalık basamak içerebilir.")
        BigDecimal temelFiyat
) {
}
