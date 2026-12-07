package com.otel.dto.response;

import java.math.BigDecimal;

public record AylikRaporDto(
        Integer ay,
        Integer gunSayisi,
        Integer kapasiteGece,
        Integer doluGece,
        BigDecimal dolulukOrani,
        Integer odemeAdedi,
        BigDecimal gelir
) {
}
