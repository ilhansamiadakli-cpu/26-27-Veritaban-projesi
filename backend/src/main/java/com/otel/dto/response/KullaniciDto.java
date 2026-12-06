package com.otel.dto.response;

import com.otel.entity.enums.Rol;

public record KullaniciDto(
        Integer id,
        String kullaniciAdi,
        Rol rol,
        Integer misafirId,
        Integer personelId,
        String adSoyad
) {
}
