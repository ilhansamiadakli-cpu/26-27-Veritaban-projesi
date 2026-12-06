package com.otel.security;

import com.otel.entity.enums.Rol;

public record AppPrincipal(
        Integer id,
        String kullaniciAdi,
        Rol rol,
        Integer misafirId,
        Integer personelId,
        String adSoyad
) {
}
