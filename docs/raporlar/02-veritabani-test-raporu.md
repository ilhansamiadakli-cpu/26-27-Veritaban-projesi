# Veritabanı Test ve Doğrulama Raporu

## 1. Genel Bilgiler

| Bilgi | Açıklama |
| --- | --- |
| Proje | Otel Rezervasyon ve Konaklama Yönetim Sistemi |
| Ders | Veritabanı Yönetim Sistemleri |
| Çalışma tarihleri | 11–12.12.2026 |
| Geliştiren | Yusuf Sercan İşçi, İlhan Sami Adaklı|
| Test ortamı | Yerel MySQL 8.0, MySQL Workbench, `otel_db` |
| Çalışma alanı | Veritabanı doğrulama, denetim kayıtları ve proje gereksinimleri |
| Durum | 15/15 toplu kontrol başarılı; zorunlu davranış testleri devam ediyor |

## 2. Çalışmanın Amacı

Dersin proje yönergesinde yer alan veritabanı gereksinimlerinin mevcut sistemde karşılanıp karşılanmadığını belirlemek, geliştirilen SQL nesnelerini test etmek ve sonuçları teslim öncesinde belgelemek amaçlanmıştır.

Bu rapor, [01 — Veritabanı ve JWT Güvenliği İyileştirme Raporu](01-veritabani-ve-jwt-guvenligi.md) belgesinin devamıdır. İlk rapordaki güvenlik çalışmaları tekrar ayrıntılandırılmamış; denetim kayıtlarına ilişkin tamamlanan düzenlemeler, GitHub entegrasyonu ve sonraki doğrulamalar ele alınmıştır.

## 3. Önceki çalışmanın tamamlanması ve GitHub entegrasyonu

10.12.2026 tarihinde gerçekleştirilen veritabanı ve JWT yapılandırma iyileştirmelerine ek olarak, denetim kayıtlarının ileride uygulama kullanıcısını ve rolünü saklayabilmesi için `islem_log` tablosuna iki sütun eklenmiştir:

| Sütun | Veri tipi | Açıklama |
| --- | --- | --- |
| uygulama_kullanici | VARCHAR(50), NULL | İşlemi gerçekleştiren uygulama kullanıcısı |
| uygulama_rol | VARCHAR(20), NULL | Uygulama kullanıcısının rolü |

Yerel MySQL veritabanında tablo yapısı ALTER TABLE ile güncellenmiş ve DESCRIBE sorgusuyla doğrulanmıştır. Tetikleyiciler yeniden oluşturulmadan önce veritabanı yedeği alınmıştır.

Rezervasyon ve ödeme tablolarındaki altı denetim tetikleyicisi, mevcut `USER()` bilgisinin yanında `@app_user` ve `@app_role` oturum değişkenlerini de kaydedebilecek şekilde güncellenmiştir.

| Tetikleyici | İşlem |
| --- | --- |
| trg_rezervasyon_ai | AFTER INSERT |
| trg_rezervasyon_au | AFTER UPDATE |
| trg_rezervasyon_ad | AFTER DELETE |
| trg_odeme_ai | AFTER INSERT |
| trg_odeme_au | AFTER UPDATE |
| trg_odeme_ad | AFTER DELETE |

Yerel veritabanında altı tetikleyicinin yeni değişkenleri içerdiği ve diğer sekiz tetikleyicinin korunduğu kontrol edilmiştir. Toplam tetikleyici sayısı 14 olarak kalmıştır.

İlgili kaynak dosyaları:

- [application.yml](../../backend/src/main/resources/application.yml)
- [01_schema.sql](../../database/01_schema.sql)
- [03_triggers.sql](../../database/03_triggers.sql)

Değişiklikler `fix/database-and-security` dalından [Pull Request #8](https://github.com/ilhansamiadakli-cpu/26-27-Veritaban-projesi/pull/8) ile 11.12.2026 tarihinde `main` dalına birleştirilmiştir. Yerel ana dal güncellenmiş ve sonraki çalışmalar için `feat/audit-log-integration` dalı oluşturulmuştur.

**Kapsam sınırı:** Yeni sütun ve tetikleyiciler hazırdır; Java backend tarafından gerçek uygulama kullanıcısının ve rolünün MySQL oturumuna aktarılması ve bağlantı havuzunda güvenli yönetimi tamamlanmış olarak değerlendirilmemiştir. Bu ek geliştirme dersin zorunlu gereksinimlerinden ayrı tutulmuştur.

## 4. Test yöntemi

12.12.2026 tarihinde önce tekil SQL sorguları, ardından `otel_db_toplu_kontrol.sql` adlı salt okunur toplu kontrol betiği yerel MySQL Workbench ortamında çalıştırılmıştır. Sonuçlar Result Grid ve Action Output ekranları üzerinden değerlendirilmiştir.

Tablo verileri bu toplu test sırasında değiştirilmemiştir. Nesne varlığı, kayıt sayısı ve hesaplama doğruluğu kontrolleri ile gerçek iş kuralı davranış testleri birbirinden ayrı tutulmuştur.

## 5. Toplu kontrol sonuçları

| No | Kontrol | Beklenen | Gerçekleşen | Sonuç |
| ---: | --- | ---: | ---: | --- |
| 1 | Zorunlu tablolar | 13 | 13 | PASS |
| 2 | Oda sayısı | ≥20 | 20 | PASS |
| 3 | Misafir sayısı | ≥50 | 50 | PASS |
| 4 | Rezervasyon sayısı | ≥200 | 201 | PASS |
| 5 | Primary Key bulunan zorunlu tablolar | 13 | 13 | PASS |
| 6 | Foreign Key sayısı (mevcut tasarım) | 14 | 14 | PASS |
| 7 | Trigger sayısı | ≥3 | 14 | PASS |
| 8 | Zorunlu Stored Procedure varlığı | 3 | 3 | PASS |
| 9 | Zorunlu View varlığı | 2 | 2 | PASS |
| 10 | Konaklama #2 oda ücreti | 6.000 TL | 6.000 TL | PASS |
| 11 | Konaklama #2 hizmet ücreti | 1.400 TL | 1.400 TL | PASS |
| 12 | Konaklama #2 toplam tutarı | 7.400 TL | 7.400 TL | PASS |
| 13 | Konaklama #2 ödenen tutar | 7.400 TL | 7.400 TL | PASS |
| 14 | Oda durum View kayıt sayısı | 20 | 20 | PASS |
| 15 | Rezervasyon detay View kayıt sayısı | 201 | 201 | PASS |

**Toplu sonuç: 15 PASS, 0 FAIL.** Bu sonuç yalnızca tabloda belirtilen kontrolleri kapsar.

### 5.1. Şema, ilişkiler ve örnek veriler

`SHOW TABLES` ve `information_schema` sorguları ile yönergede istenen 13 tablonun tamamı, 13 birincil anahtar ve mevcut tasarımdaki 14 yabancı anahtar ilişkisi doğrulanmıştır. Veritabanında ayrıca dört View bulunmaktadır. Örnek veri sayıları yönergedeki minimumları karşılamaktadır; 201. rezervasyon önceki uygulama testi sırasında oluşturulmuştur.

Oda tipinin ayrı tabloda tutulması ve konaklama-ek hizmet ilişkisinin ara tabloyla modellenmesi normalizasyonu desteklemektedir. Bununla birlikte tam 3NF analizi ve ER diyagramının güncel şemayla karşılaştırılması henüz tamamlanmamıştır.

## 6. Stored Procedure testleri

Veritabanında altı saklı yordam bulunmaktadır: `sp_bos_odalar`, `sp_konaklama_tutar`, `sp_aylik_rapor`, `sp_checkin`, `sp_checkout` ve `sp_rezervasyon_kontrol`. Yönergede özellikle istenen ilk üç yordam aşağıdaki senaryolarda çalıştırılmıştır.

### 6.1. Müsait oda arama

```sql
CALL sp_bos_odalar('2026-12-12', '2026-12-13', NULL, 1);
```

Belirtilen tarihler için tek kişilik aramada 15 oda listelenmiştir. Oda tipi parametresine NULL verilerek tüm tipler aranmıştır. Sonuçlarda gece sayısı 1; Standart, Deluxe ve Suit oda fiyatları sırasıyla 1.500, 2.500 ve 4.000 TL olarak görüntülenmiştir. Mevcut #201 rezervasyonunun 101 numaralı odası sonuçlarda bulunmamıştır.

**Sonuç:** Seçilen senaryo başarılıdır. Bu sorgu, doğrudan çakışan rezervasyon INSERT işleminin reddedilmesini kanıtlamaz.

### 6.2. Konaklama tutarı hesaplama

```sql
CALL sp_konaklama_tutar(2, @oda, @hizmet, @toplam, @odenen);
SELECT @oda, @hizmet, @toplam, @odenen;
```

| Hesaplanan değer | Sonuç |
| --- | ---: |
| Oda ücreti | 6.000 TL |
| Ek hizmet tutarı | 1.400 TL |
| Toplam tutar | 7.400 TL |
| Ödenen tutar | 7.400 TL |

Oda ücreti, her gece için geçerli sezon fiyatı veya temel fiyat kullanılarak bağımsız bir SQL sorgusuyla hesaplanmıştır. Ek hizmet tutarı `SUM(adet * birim_fiyat)`, ödeme tutarı `SUM(tutar)` ile ayrı olarak kontrol edilmiştir.

**Sonuç:** Konaklama #2 için dört hesaplama sonucu bağımsız sorgularla eşleşmiştir.

### 6.3. Aylık doluluk ve gelir raporu

```sql
CALL sp_aylik_rapor(2026);
```

| Ay | Kapasite (oda-gece) | Dolu gece | Doluluk (%) | Ödeme adedi | Gelir (TL) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Ocak | 620 | 0 | 0,00 | 0 | 0 |
| Şubat | 560 | 0 | 0,00 | 0 | 0 |
| Mart | 620 | 0 | 0,00 | 0 | 0 |
| Nisan | 600 | 0 | 0,00 | 0 | 0 |
| Mayıs | 620 | 0 | 0,00 | 0 | 0 |
| Haziran | 600 | 0 | 0,00 | 0 | 0 |
| Temmuz | 620 | 0 | 0,00 | 0 | 0 |
| Ağustos | 620 | 6 | 0,97 | 0 | 0 |
| Eylül | 600 | 109 | 18,17 | 37 | 299.450 |
| Ekim | 620 | 122 | 19,68 | 37 | 299.450 |
| Kasım | 600 | 135 | 22,50 | 41 | 316.750 |
| Aralık | 620 | 120 | 19,35 | 13 | 113.550 |
| **Toplam** | **7.300** | **492** | — | **128** | **1.029.200** |

Ödeme adetleri ve gelirler doğrudan ödeme tablosundan aylık gruplama ile hesaplanmış ve prosedür sonuçlarıyla eşleşmiştir. Rapor değerleri daha önce yönetici panelinde görülen yıllık toplamlarla da tutarlıdır.

**Sonuç:** 12 aylık rapor üretilmiş ve gelir hesaplaması doğrulanmıştır. Doluluk oranları gösterilen kapasite ve dolu gece sayılarıyla tutarlıdır; dolu gece sayılarının temel rezervasyon kayıtlarından bağımsız doğrulaması henüz yapılmamıştır.

## 7. View ve denetim kayıtları

| Nesne | Gözlenen sonuç |
| --- | --- |
| v_bugun_giris_cikis | 3 bekleyen giriş kaydı; oda 305, 401 ve 402 |
| v_oda_durum | 20 odanın durumu, son temizlik tarihi ve aktif konaklama bilgileri |
| v_rezervasyon_detay | 201 kayıt; rezervasyon tablosuyla sayı eşleşiyor |
| islem_log | #201 rezervasyonuna ait INSERT ve UPDATE kayıtları |
| Trigger envanteri | 14 tetikleyici |

Yönergede zorunlu tutulan iki View başarıyla sorgulanmıştır. Daha önce oluşturulan #201 rezervasyonunun ekleme ve onaylama işlemlerine ilişkin denetim kayıtları hem veritabanında hem yönetici panelinde görüntülenmiştir. Bu kayıtlar tetikleyici güncellemesinden önce oluşmuştur; yeni kullanıcı/rol sütunlarının uygulama üzerinden doldurulduğunu veya ödeme ve silme tetikleyicilerinin doğru çalıştığını kanıtlamaz.

## 8. İndeks kontrolü

`information_schema.STATISTICS` sorgusu 45 indeks-sütun satırı döndürmüştür. Birleşik indekslerin birden fazla satır üretebilmesi nedeniyle bu değer 45 ayrı indeks olarak yorumlanmamıştır.

İndeks varlığı kontrol edilmiştir. Yönergenin istediği indeksli ve indekssiz sorgu sürelerinin karşılaştırılması ayrı bir performans testi olarak ele alınmalıdır. Depodaki [PERFORMANS.md](../PERFORMANS.md) belgesi bu aşamada yeniden doğrulanmış sayılmamıştır.

## 9. Sonraki zorunlu testler

- [ ] Çakışan rezervasyonun veritabanı seviyesinde reddedilmesi.
- [ ] Check-in ve check-out işlemlerinde oda durumunun tetikleyicilerle otomatik güncellenmesi.
- [ ] Rezervasyon ve ödeme denetim tetikleyicilerinin davranış testleri.
- [ ] Başarısız check-out işleminde ROLLBACK ve başarılı check-out işleminin doğrulanması.
- [ ] İndeksli ve indekssiz sorguların performans karşılaştırması.
- [ ] 3NF ve ER diyagramı güncellik kontrolü.
- [ ] REST API, JWT rol yetkilendirme ve frontend gereksinimlerinin doğrulanması.
- [ ] Test koleksiyonu, nihai rapor ve zorunlu sunum videosunun teslim için hazırlanması.

Bu aşamadan sonra öncelik ders yönergesindeki zorunlu gereksinimlerdir. Yönerge dışındaki geliştirmeler, zorunlu testler tamamlanmadan kapsamı genişletmeyecek şekilde ayrı tutulacaktır.

## 10. Sonuç

Önceki güvenlik ve denetim kaydı düzenlemeleri ana dala birleştirilmiş; yerel veritabanında gerçekleştirilen toplu doğrulamada 15 kontrolün tamamı başarılı olmuştur. Zorunlu tablo ve örnek veri sayıları, ilişkiler, saklı yordamlar ve görünümler doğrulanmış; seçilen konaklama ve gelir hesaplama senaryoları bağımsız sorgularla karşılaştırılmıştır.

Bu doğrulama aşamasında yeni uygulama kodu değişikliği gerekmemiştir. Sonuçlar yerel test çıktılarından elde edilmiştir; tüm projenin teslim için hazır olduğu veya bütün iş kurallarının doğrulandığı anlamına gelmez. Gerçek parolalar, JWT anahtarları ve yerel veritabanı yedekleri rapora dahil edilmemiştir.
