package com.otel.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CheckinRequest(
        @NotNull(message = "Rezervasyon kimliği zorunludur.")
        @Min(value = 1, message = "Geçersiz rezervasyon kimliği.")
        Integer rezervasyonId
) {
}
