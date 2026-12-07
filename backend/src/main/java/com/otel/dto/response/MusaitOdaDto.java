package com.otel.dto.response;

import java.math.BigDecimal;

public record MusaitOdaDto(
        Integer odaId,
        String odaNo,
        Integer kat,
        Integer odaTipiId,
        String tipAdi,
        Integer kapasite,
        Integer geceSayisi,
        BigDecimal toplamTutar
) {
}
