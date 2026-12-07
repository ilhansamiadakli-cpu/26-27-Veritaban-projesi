package com.otel.dto.request;

import com.otel.entity.enums.Rol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PersonelHesapRequest(
        @NotBlank(message = "Kullanıcı adı zorunludur.")
        @Pattern(
                regexp = "^[a-zA-Z0-9_.]{3,30}$",
                message = "Kullanıcı adı 3–30 karakter olmalı ve yalnızca harf, rakam, '_' veya '.' içermelidir."
        )
        String kullaniciAdi,

        @NotBlank(message = "Şifre zorunludur.")
        @Size(min = 8, max = 64, message = "Şifre 8–64 karakter olmalıdır.")
        @Pattern(
                regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$",
                message = "Şifre en az bir harf ve bir rakam içermelidir."
        )
        String sifre,

        @NotNull(message = "Hesap rolü zorunludur.")
        Rol rol
) {
}
