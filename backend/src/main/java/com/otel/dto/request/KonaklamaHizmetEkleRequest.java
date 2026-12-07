package com.otel.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record KonaklamaHizmetEkleRequest(
        @NotNull(message = "Ek hizmet seçimi zorunludur.")
        @Min(value = 1, message = "Geçersiz ek hizmet kimliği.")
        Integer ekHizmetId,

        @NotNull(message = "Adet zorunludur.")
        @Min(value = 1, message = "Adet en az 1 olmalıdır.")
        @Max(value = 100, message = "Adet en fazla 100 olabilir.")
        Integer adet
) {
}
