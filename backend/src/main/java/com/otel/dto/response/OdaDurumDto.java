package com.otel.dto.response;

import com.otel.entity.enums.OdaDurum;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record OdaDurumDto(
        Integer odaId,
        String odaNo,
        Integer kat,
        String tipAdi,
        OdaDurum durum,
        LocalDateTime sonTemizlikTarihi,
        Integer aktifKonaklamaId,
        String aktifMisafir,
        LocalDate planlananCikis
) {
}
