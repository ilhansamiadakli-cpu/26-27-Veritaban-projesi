package com.otel.dto.request;

import com.otel.entity.enums.KimlikTuru;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record RegisterRequest(
        @NotBlank(message = "Kullanıcı adı zorunludur.")
        @Pattern(regexp = "^[a-zA-Z0-9_.]{3,30}$", message = "Kullanıcı adı 3-30 karakter (harf, rakam, _, .) olmalıdır.")
        String kullaniciAdi,

        @NotBlank(message = "Şifre zorunludur.")
        @Size(min = 8, max = 64, message = "Şifre 8-64 karakter olmalıdır.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Şifre en az 1 harf ve 1 rakam içermelidir.")
        String sifre,

        @NotBlank(message = "Ad zorunludur.")
        @Size(min = 2, max = 50, message = "Ad 2-50 karakter olmalıdır.")
        String ad,

        @NotBlank(message = "Soyad zorunludur.")
        @Size(min = 2, max = 50, message = "Soyad 2-50 karakter olmalıdır.")
        String soyad,

        @NotNull(message = "Kimlik türü zorunludur.")
        KimlikTuru kimlikTuru,

        @NotBlank(message = "Kimlik numarası zorunludur.")
        @Size(max = 20, message = "Kimlik numarası en fazla 20 karakter olabilir.")
        String kimlikNo,

        @NotBlank(message = "Telefon zorunludur.")
        @Pattern(regexp = "^0[0-9]{10}$", message = "Telefon 0 ile başlayan 11 haneli numara olmalıdır.")
        String telefon,

        @NotBlank(message = "E-posta zorunludur.")
        @Email(message = "Geçerli bir e-posta adresi giriniz.")
        @Size(max = 120, message = "E-posta en fazla 120 karakter olabilir.")
        String eposta,

        @NotNull(message = "Doğum tarihi zorunludur.")
        @Past(message = "Doğum tarihi geçmiş bir tarih olmalıdır.")
        LocalDate dogumTarihi
) {
}
