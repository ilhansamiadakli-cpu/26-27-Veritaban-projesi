package com.otel.dto.response;

import com.otel.entity.enums.RezervasyonDurum;
import java.time.LocalDate;

public record BugunHareketDto(
        String hareket,
        Integer rezervasyonId,
        Integer konaklamaId,
        Integer misafirId,
        String misafirAdSoyad,
        String telefon,
        Integer odaId,
        String odaNo,
        LocalDate girisTarihi,
        LocalDate cikisTarihi,
        Integer kisiSayisi,
        RezervasyonDurum rezervasyonDurumu,
        String islemDurumu
) {
}
