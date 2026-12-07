package com.otel.dto.response;

import java.math.BigDecimal;

public record OdaTipiDto(
        Integer id,
        String tipAdi,
        Integer kapasite,
        String aciklama,
        BigDecimal temelFiyat
) {
}
