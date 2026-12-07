package com.otel.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RezervasyonOlusturRequest(
        @NotNull(message = "Oda seçimi zorunludur.")
        @Min(value = 1, message = "Geçersiz oda kimliği.")
        Integer odaId,

        @NotNull(message = "Giriş tarihi zorunludur.")
        LocalDate girisTarihi,

        @NotNull(message = "Çıkış tarihi zorunludur.")
        LocalDate cikisTarihi,

        @NotNull(message = "Kişi sayısı zorunludur.")
        @Min(value = 1, message = "Kişi sayısı en az 1 olmalıdır.")
        Integer kisiSayisi
) {
}
