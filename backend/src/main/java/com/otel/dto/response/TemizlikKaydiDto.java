package com.otel.dto.response;

import com.otel.entity.enums.OdaDurum;

public record TemizlikKaydiDto(
        Integer id,
        Integer odaId,
        OdaDurum odaDurum
) {
}
