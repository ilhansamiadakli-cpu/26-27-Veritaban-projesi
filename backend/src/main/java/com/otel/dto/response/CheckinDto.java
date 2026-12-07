package com.otel.dto.response;

public record CheckinDto(
        Integer konaklamaId,
        Integer rezervasyonId,
        String odaNo
) {
}
