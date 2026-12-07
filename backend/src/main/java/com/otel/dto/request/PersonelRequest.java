package com.otel.dto.request;

import com.otel.entity.enums.Gorev;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record PersonelRequest(
        @NotBlank(message = "Ad zorunludur.")
        @Size(min = 2, max = 50, message = "Ad 2–50 karakter olmalıdır.")
        String ad,

        @NotBlank(message = "Soyad zorunludur.")
        @Size(min = 2, max = 50, message = "Soyad 2–50 karakter olmalıdır.")
        String soyad,

        @NotNull(message = "Görev zorunludur.")
        Gorev gorev,

        @NotNull(message = "İşe giriş tarihi zorunludur.")
        LocalDate iseGirisTarihi,

        @Valid
        PersonelHesapRequest hesap
) {
}
