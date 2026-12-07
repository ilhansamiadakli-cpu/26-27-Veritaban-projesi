package com.otel.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record SezonFiyatiRequest(
        @NotNull(message = "Oda tipi seçimi zorunludur.")
        @Min(value = 1, message = "Geçersiz oda tipi kimliği.")
        Integer odaTipiId,

        @NotBlank(message = "Sezon adı zorunludur.")
        @Size(min = 2, max = 50, message = "Sezon adı 2–50 karakter olmalıdır.")
        String sezonAdi,

        @NotNull(message = "Başlangıç tarihi zorunludur.")
        LocalDate baslangicTarihi,

        @NotNull(message = "Bitiş tarihi zorunludur.")
        LocalDate bitisTarihi,

        @NotNull(message = "Gecelik fiyat zorunludur.")
        @DecimalMin(value = "0.01", message = "Gecelik fiyat sıfırdan büyük olmalıdır.")
        @Digits(integer = 8, fraction = 2, message = "Gecelik fiyat en fazla 2 ondalık basamak içerebilir.")
        BigDecimal gecelikFiyat
) {
}
