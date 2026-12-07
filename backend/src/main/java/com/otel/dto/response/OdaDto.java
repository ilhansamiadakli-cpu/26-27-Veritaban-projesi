package com.otel.dto.response;

import com.otel.entity.enums.OdaDurum;

public record OdaDto(
        Integer id,
        String odaNo,
        Integer kat,
        Integer odaTipiId,
        String tipAdi,
        OdaDurum durum
) {
}
