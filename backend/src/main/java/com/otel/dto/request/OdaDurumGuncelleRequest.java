package com.otel.dto.request;

import com.otel.entity.enums.OdaDurum;
import jakarta.validation.constraints.NotNull;

public record OdaDurumGuncelleRequest(
        @NotNull(message = "Oda durumu zorunludur.")
        OdaDurum durum
) {
}
