package com.otel.dto.response;

import com.otel.entity.enums.Gorev;
import java.time.LocalDate;

public record PersonelDto(
        Integer id,
        String ad,
        String soyad,
        Gorev gorev,
        LocalDate iseGirisTarihi,
        String kullaniciAdi
) {
}
