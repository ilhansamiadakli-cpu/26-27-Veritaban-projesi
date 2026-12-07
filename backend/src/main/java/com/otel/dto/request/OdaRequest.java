package com.otel.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OdaRequest(
        @NotBlank(message = "Oda numarası zorunludur.")
        @Size(max = 10, message = "Oda numarası en fazla 10 karakter olabilir.")
        String odaNo,

        @NotNull(message = "Kat bilgisi zorunludur.")
        @Min(value = -2, message = "Kat en az -2 olabilir.")
        @Max(value = 50, message = "Kat en fazla 50 olabilir.")
        Integer kat,

        @NotNull(message = "Oda tipi seçimi zorunludur.")
        @Min(value = 1, message = "Geçersiz oda tipi kimliği.")
        Integer odaTipiId
) {
}
