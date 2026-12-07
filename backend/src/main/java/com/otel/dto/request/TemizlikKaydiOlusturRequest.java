package com.otel.dto.request;

import com.otel.entity.enums.TemizlikDurum;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TemizlikKaydiOlusturRequest(
        @NotNull(message = "Oda kimliği zorunludur.")
        @Min(value = 1, message = "Geçersiz oda kimliği.")
        Integer odaId,

        @NotNull(message = "Personel kimliği zorunludur.")
        @Min(value = 1, message = "Geçersiz personel kimliği.")
        Integer personelId,

        @NotNull(message = "Temizlik durumu zorunludur.")
        TemizlikDurum durum
) {
}
