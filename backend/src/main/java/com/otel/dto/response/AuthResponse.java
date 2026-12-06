package com.otel.dto.response;

import java.time.LocalDateTime;

public record AuthResponse(
        String token,
        String tokenTipi,
        LocalDateTime bitisZamani,
        KullaniciDto kullanici
) {
}
