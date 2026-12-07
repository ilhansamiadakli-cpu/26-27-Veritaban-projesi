package com.otel.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;

public record IslemLogDto(
        Long id,
        String tabloAdi,
        String islem,
        Integer kayitId,
        JsonNode eskiDeger,
        JsonNode yeniDeger,
        String dbKullanici,
        LocalDateTime islemZamani
) {
}
