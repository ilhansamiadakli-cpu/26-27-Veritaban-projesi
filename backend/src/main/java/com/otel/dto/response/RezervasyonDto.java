package com.otel.dto.response;

import com.otel.entity.enums.RezervasyonDurum;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record RezervasyonDto(
        Integer id,
        Integer misafirId,
        String misafirAdSoyad,
        String misafirEposta,
        Integer odaId,
        String odaNo,
        String tipAdi,
        LocalDate girisTarihi,
        LocalDate cikisTarihi,
        Integer geceSayisi,
        Integer kisiSayisi,
        RezervasyonDurum durum,
        LocalDateTime olusturmaZamani,
        BigDecimal odaTutari,
        Integer konaklamaId
) {
}
