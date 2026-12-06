package com.otel.exception;

import java.util.Arrays;
import java.util.Optional;
import org.springframework.http.HttpStatus;

public enum ErrorCode {

    // SPEC.md §5.6 — Veritabanı iş kuralı hata kodları (SQLSTATE '45000')
    ERR_CAKISMA(50001, HttpStatus.CONFLICT, "Seçilen oda bu tarihlerde dolu."),
    ERR_GECERSIZ_TARIH(50002, HttpStatus.BAD_REQUEST, "Çıkış tarihi giriş tarihinden sonra olmalıdır."),
    ERR_KAPASITE_ASIMI(50003, HttpStatus.BAD_REQUEST, "Kişi sayısı oda kapasitesini aşıyor."),
    ERR_ODA_BULUNAMADI(50004, HttpStatus.NOT_FOUND, "Oda bulunamadı."),
    ERR_ODA_BAKIMDA(50005, HttpStatus.CONFLICT, "Bakımdaki odaya rezervasyon yapılamaz."),
    ERR_SURE_ASIMI(50006, HttpStatus.BAD_REQUEST, "Konaklama en fazla 30 gece olabilir."),
    ERR_GECERSIZ_YIL(50007, HttpStatus.BAD_REQUEST, "Yıl 2000–2100 arasında olmalıdır."),
    ERR_IPTAL_GERI_ALINAMAZ(50008, HttpStatus.CONFLICT, "İptal edilmiş rezervasyon yeniden açılamaz."),
    ERR_SEZON_CAKISMA(50010, HttpStatus.CONFLICT, "Bu oda tipi için tarih aralığı başka bir sezonla çakışıyor."),
    ERR_KONAKLAMA_KAPALI(50020, HttpStatus.CONFLICT, "Kapanmış konaklamaya hizmet eklenemez."),
    ERR_REZERVASYON_BULUNAMADI(50030, HttpStatus.NOT_FOUND, "Rezervasyon bulunamadı."),
    ERR_REZERVASYON_ONAYSIZ(50031, HttpStatus.CONFLICT, "Yalnızca onaylı rezervasyona giriş yapılabilir."),
    ERR_CHECKIN_TARIHI(50032, HttpStatus.CONFLICT, "Bugün bu rezervasyonun tarih aralığında değil."),
    ERR_ZATEN_CHECKIN(50033, HttpStatus.CONFLICT, "Bu rezervasyon için giriş zaten yapılmış."),
    ERR_ODA_HAZIR_DEGIL(50034, HttpStatus.CONFLICT, "Oda henüz hazır değil (boş durumda değil)."),
    ERR_KONAKLAMA_BULUNAMADI(50040, HttpStatus.NOT_FOUND, "Konaklama bulunamadı."),
    ERR_ZATEN_CHECKOUT(50041, HttpStatus.CONFLICT, "Bu konaklama için çıkış zaten yapılmış."),
    ERR_ODEME_TUTARI(50042, HttpStatus.CONFLICT, "Ödeme tutarı kalan borca eşit değil."),

    // Uygulama ve MySQL kısıt hata kodları
    ERR_DOGRULAMA(null, HttpStatus.BAD_REQUEST, "Girilen bilgiler geçersiz."),
    ERR_KIMLIK(null, HttpStatus.UNAUTHORIZED, "Kimlik doğrulama başarısız."),
    ERR_YETKISIZ(null, HttpStatus.FORBIDDEN, "Bu işlem için yetkiniz yok."),
    ERR_BULUNAMADI(null, HttpStatus.NOT_FOUND, "İstenen kayıt bulunamadı."),
    ERR_IPTAL_EDILEMEZ(null, HttpStatus.CONFLICT, "Bu rezervasyon artık iptal edilemez."),
    ERR_DURUM_GECISI(null, HttpStatus.CONFLICT, "Bu durum değişikliğine izin verilmiyor."),
    ERR_TEKRAR_KAYIT(null, HttpStatus.CONFLICT, "Bu kayıt zaten mevcut."),
    ERR_KAYIT_KULLANIMDA(null, HttpStatus.CONFLICT, "Bu kayıt başka kayıtlarda kullanıldığı için silinemez."),
    ERR_GECERSIZ_REFERANS(null, HttpStatus.BAD_REQUEST, "İlişkili kayıt bulunamadı."),
    ERR_KISIT_IHLALI(null, HttpStatus.BAD_REQUEST, "Veritabanı kısıtı ihlal edildi."),
    ERR_DEGER_COK_UZUN(null, HttpStatus.BAD_REQUEST, "Girilen değer izin verilen uzunluğu aşıyor."),
    ERR_SUNUCU(null, HttpStatus.INTERNAL_SERVER_ERROR, "Beklenmeyen bir sunucu hatası oluştu.");

    private final Integer errno;
    private final HttpStatus httpStatus;
    private final String mesaj;

    ErrorCode(Integer errno, HttpStatus httpStatus, String mesaj) {
        this.errno = errno;
        this.httpStatus = httpStatus;
        this.mesaj = mesaj;
    }

    public Integer getErrno() {
        return errno;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getMesaj() {
        return mesaj;
    }

    public static Optional<ErrorCode> fromErrno(int errno) {
        return Arrays.stream(values())
                .filter(code -> code.errno != null && code.errno == errno)
                .findFirst();
    }
}
