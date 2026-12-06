# Faz 1 — Veritabanı Mimarisi ve Sunum Özeti

Bu belge, **Otel Rezervasyon ve Konaklama Yönetim Sistemi** projesinin veritabanı katmanını (`database/01_schema.sql` – `05_seed.sql`) tahtada sunum yaparken veya sözlü savunmada hızlı ve eksiksiz anlatabilmek için hazırlanmıştır. Tüm nesneler **MySQL 8.0+**, `InnoDB` motoru, `utf8mb4` (`utf8mb4_0900_ai_ci`) karakter seti ve `+03:00` saat dilimi üzerinde doğrulanmıştır.

---

## 1. Genel Mimari ve 3NF Tasarım Mantığı

Sistem tek bir oteli yönetir ve **13 adet 3NF (Üçüncü Normal Form)** tablosundan oluşur. Tüm tablolarda tek sütunlu yapay birincil anahtar (`id`) bulunur; bu nedenle bileşik anahtar kaynaklı kısmi bağımlılık (2NF ihlali) mümkün değildir. Tüm alanlar atomiktir (1NF) ve anahtar dışı sütunlar arasında geçişli bağımlılık yoktur (3NF).

### 13 Tablonun Görev Özeti

| # | Tablo | Tek Satırlık Görevi |
|---|---|---|
| 1 | `oda_tipi` | Oda kategorilerini (Standart, Deluxe, Suit), kapasite ve temel gecelik fiyatı tutar. |
| 2 | `oda` | Fiziksel odaları (`oda_no`, `kat`), bağlı olduğu `oda_tipi_id` ve anlık durumunu (`BOS`/`DOLU`/`TEMIZLIKTE`/`BAKIMDA`) tutar. |
| 3 | `sezon_fiyati` | Belirli tarih aralıkları (Yaz, Yılbaşı vb.) için oda tipi bazlı özel gecelik fiyatları tutar. |
| 4 | `misafir` | Otel müşterilerinin kimlik, iletişim ve doğum tarihi bilgilerini tutar. |
| 5 | `personel` | Resepsiyon, kat görevlisi ve yönetici personel kayıtlarını tutar. |
| 6 | `kullanici` | Sisteme giriş yapan hesapları (`kullanici_adi`, BCrypt `sifre_hash`, `rol`) ve ilgili misafir/personel bağını tutar. |
| 7 | `rezervasyon` | Misafirlerin oda bazlı tarih aralığı (`giris_tarihi`, `cikis_tarihi`), kişi sayısı ve rezervasyon durumunu tutar. |
| 8 | `konaklama` | Onaylı bir rezervasyonun gerçek check-in / check-out zamanlarını ve işlemi yapan personelleri tutar (`rezervasyon_id` benzersizdir). |
| 9 | `ek_hizmet` | Otelin sunduğu ek hizmet kataloğunu (Kahvaltı, Spa, Otopark vb.) ve güncel birim fiyatını tutar. |
| 10 | `konaklama_hizmeti` | Açık bir konaklamaya eklenen hizmet satırlarını (`adet`, satış anındaki `birim_fiyat`, `tarih`) tutar. |
| 11 | `odeme` | Check-out sırasında alınan kesinleşmiş ödemeleri (`tutar`, `NAKIT`/`KART`, `odeme_zamani`) tutar; gelirin tek doğru kaynağıdır. |
| 12 | `temizlik_kaydi` | Odalar için kat görevlilerinin yaptığı temizlik/bakım bildirimlerini (`TAMAMLANDI`/`BAKIM_GEREKLI`) tutar. |
| 13 | `islem_log` | `rezervasyon` ve `odeme` tablolarındaki her `INSERT`/`UPDATE`/`DELETE` işleminin JSON eski/yeni anlık görüntüsünü tutan denetim (audit) tablosudur. |

### Türetilmiş Veriler Neden Tabloda Tutulmaz?
- **Rezervasyon tutarı (`rezervasyon` tablosunda yoktur):** Sezon fiyatları veya tarihler değiştiğinde saklanan tutar bayatlayacağı için `fn_oda_ucreti(...)` fonksiyonu ile her zaman dinamik hesaplanır.
- **Misafir yaşı (`misafir` tablosunda yoktur):** `dogum_tarihi` alanından hesaplanır; aksi halde her yıl güncellenmesi gerekir.
- **Konaklama durumu (`konaklama` tablosunda yoktur):** `cikis_zamani IS NULL` ise konaklama açıktır, doluysa kapanmıştır.
- **Önemli 3NF istisnası — `konaklama_hizmeti.birim_fiyat`:** Bu sütun `ek_hizmet.birim_fiyat`'ın kopyası gibi görünse de **fonksiyonel bağımlı değildir**; hizmetin *satıldığı andaki* tarihsel birim fiyatıdır (fatura satırı ilkesi). Yönetici ertesi gün kahvaltı fiyatını artırsa bile dünkü açık konaklamanın borcu geriye dönük değişmez.

### Kritik `CHECK` / `UNIQUE` / `FK` Kısıtları Neyi Engeller?
- **`ck_kullanici_baglanti` (Özel ayrık bağ kısıtı):** `rol = 'MISAFIR'` ise `misafir_id` dolu ve `personel_id` NULL; `rol IN ('RESEPSIYON','YONETICI')` ise `personel_id` dolu ve `misafir_id` NULL olmak zorundadır. Hem misafir hem personel olan veya sahipsiz hesap oluşmasını veritabanı seviyesinde engeller.
- **Tüm FK'lerde `ON DELETE RESTRICT`:** Kullanımda olan bir oda tipi, ek hizmet veya misafir kaydının kazara silinmesini engeller (MySQL `1451` → API `409 ERR_KAYIT_KULLANIMDA`). Ayrıca `kullanici` tablosunda `SET NULL`/`CASCADE` yerine `RESTRICT` kullanılması, MySQL'in `CHECK` içindeki FK sütununda referential action yasaklaması (`ERROR 3823`) sorununu çözer.
- **`ck_rezervasyon_tarih` & `ck_rezervasyon_sure`:** `cikis_tarihi > giris_tarihi` ve `DATEDIFF(cikis_tarihi, giris_tarihi) <= 30` ile 0/negatif gece veya 30 geceden uzun rezervasyonları engeller.
- **`ck_misafir_tc` & `uq_misafir_kimlik` & `uq_misafir_eposta`:** T.C. kimlik numarasının `0` ile başlamayan 11 rakam olmasını (`REGEXP_LIKE`), aynı kimlik veya e-postayla mükerrer misafir kaydını engeller.
- **`uq_konaklama_rezervasyon` & `ck_konaklama_cikis_personel`:** Bir rezervasyona iki kez check-in yapılmasını ve `cikis_zamani` ile `cikis_personel_id` alanlarından birinin dolu diğerinin boş kalmasını engeller.
- **Tüm tablolar `ENGINE=InnoDB`:** `islem_log` dahil her tablo transaction ve `ROLLBACK` kapsamındadır; başarısız bir check-out geride "hayalet log" bırakamaz.

---

## 2. Fonksiyon ve 6 Saklı Yordam (Stored Procedure)

### `fn_oda_ucreti(p_oda_tipi_id, p_giris, p_cikis)` Çalışma Mantığı
- Önce tarih kontrolü yapar (`p_cikis <= p_giris` veya `NULL` ise `50002 ERR_GECERSIZ_TARIH`).
- `WITH RECURSIVE geceler` CTE'si ile `[p_giris, p_cikis)` aralığındaki her geceyi tek tek satır olarak üretir (çıkış günü dahil edilmez).
- Her gece için `sezon_fiyati` tablosunda o oda tipine ve o geceye denk gelen (`gece BETWEEN baslangic_tarihi AND bitis_tarihi`) sezon fiyatını arar; yoksa `COALESCE(..., ot.temel_fiyat)` ile oda tipinin temel fiyatına (fallback) düşer.
- Gece gece toplandığı için **iki farklı sezona yayılan** rezervasyonlar (ör. 28 Aralık – 8 Ocak: 9 gece Yılbaşı × 3000 + 2 gece Standart × 1500 = `30000.00`) hatasız hesaplanır.

### 6 Saklı Yordamın Görevleri

| Saklı Yordam | Görevi ve Kilit Özelliği |
|---|---|
| `sp_rezervasyon_kontrol` | Yalnızca `rezervasyon` `BEFORE INSERT/UPDATE` trigger'larından çağrılır. Önce `oda` satırını `FOR UPDATE` ile kilitleyerek eşzamanlı rezervasyonları sıraya sokar; ardından kapasite (`50003`), bakım durumu (`50005`) ve `FOR SHARE` kilitli okumayla tarih çakışmasını (`50001`) denetler. |
| `sp_bos_odalar` | Verilen tarih aralığı, opsiyonel oda tipi ve kişi sayısına göre `BAKIMDA` olmayan ve çakışan aktif rezervasyonu bulunmayan odaları `fn_oda_ucreti` toplam tutarıyla birlikte sıralı döner. Anlık `DOLU`/`TEMIZLIKTE` durumu gelecek tarih aramasını etkilemez. |
| `sp_konaklama_tutar` | Sadece `OUT` parametrelerle (`p_oda_tutari`, `p_hizmet_tutari`, `p_toplam`, `p_odenen`) hesap döner; result set üretmez (böylece `sp_checkout` içinden güvenle çağrılır). |
| `sp_aylik_rapor` | Verilen yıl (2000–2100) için `WITH RECURSIVE` ile 12 ay üretir; ay sınırını aşan rezervasyonları `GREATEST`/`LEAST` ile gün bazında doğru aya böler ve doluluk oranı (%) ile ödeme toplamını (nakit esası) döner. |
| `sp_checkin` | `START TRANSACTION` içinde rezervasyonu `FOR UPDATE` ile kilitler; `ONAYLI` olduğunu (`50031`), bugünün tarih aralığında olduğunu (`50032`), daha önce check-in yapılmadığını (`50033`) ve odanın `BOS` olduğunu (`50034`) doğrulayıp `konaklama` kaydı açar (trigger odayı `DOLU` yapar) ve `COMMIT` eder. |
| `sp_checkout` | Check-out, ödeme alma, hesap tutarlılığı kontrolü ve rezervasyon kapanışını tek atomik transaction içinde yürütür. |

### `sp_checkout` Atomik `START TRANSACTION` / `ROLLBACK` / `RESIGNAL` Akışı
Prosedür başında tanımlanan `DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;` bloğu, herhangi bir adımda fırlatılan özel hata veya kısıt ihlalinde **trigger etkileri dahil tüm değişiklikleri geri alır** ve orijinal hata kodunu (`MYSQL_ERRNO`) aynen uygulamaya iletir:

1. **Adım 0 (Kilitle ve Doğrula):** `konaklama` satırı `FOR UPDATE` ile kilitlenir. Kayıt yoksa `50040`, `cikis_zamani` zaten doluysa `50041 ERR_ZATEN_CHECKOUT` fırlatılır.
2. **Adım 1 (Konaklamayı Kapat):** `konaklama.cikis_zamani` ve `cikis_personel_id` güncellenir → `trg_konaklama_au` otomatik olarak odayı `TEMIZLIKTE` yapar.
3. **Adım 2 (Ödemeyi Kaydet):** `odeme` tablosuna satır eklenir → `trg_odeme_ai` otomatik olarak `islem_log`'a kayıt yazar.
4. **Adım 3 (Hesabı Doğrula):** `CALL sp_konaklama_tutar(...)` ile toplam borç ve ödenen tutar hesaplanır. `v_odenen <> v_toplam` ise `50042 ERR_ODEME_TUTARI` fırlatılır → **`EXIT HANDLER` devreye girer:** Adım 1'deki `konaklama` güncellemesi, trigger'ın odayı `TEMIZLIKTE` yapması, Adım 2'deki `odeme` satırı ve `islem_log` kaydı **tek seferde `ROLLBACK` ile geri alınır**; oda `DOLU` kalır, ödeme `0` kalır, log sayısı değişmez.
5. **Adım 4 (Tamamla ve Onayla):** Tutar tam eşitse `rezervasyon.durum = 'TAMAMLANDI'` yapılır (`trg_rezervasyon_au` log yazar) ve `COMMIT` ile tüm işlem kalıcı hale gelir.

---

## 3. 14 Tetikleyici (Trigger) Rehberi

| # | Trigger Adı | Tablo | Zamanlama | Ne Yapar? |
|---|---|---|---|---|
| 1 | `trg_rezervasyon_bi` | `rezervasyon` | `BEFORE INSERT` | `NEW.durum <> 'IPTAL'` ise `sp_rezervasyon_kontrol` ile kapasite, bakım ve tarih çakışmasını kontrol eder. |
| 2 | `trg_rezervasyon_bu` | `rezervasyon` | `BEFORE UPDATE` | `IPTAL` rezervasyonun yeniden açılmasını engeller (`50008`); oda/tarih/kişi değiştiyse `sp_rezervasyon_kontrol` çağırır. |
| 3 | `trg_konaklama_ai` | `konaklama` | `AFTER INSERT` | Açık check-in eklendiğinde (`cikis_zamani IS NULL`) ilgili odayı `DOLU` yapar. |
| 4 | `trg_konaklama_au` | `konaklama` | `AFTER UPDATE` | Konaklama kapandığında (`OLD.cikis_zamani IS NULL` → dolu) ilgili odayı `TEMIZLIKTE` yapar. |
| 5 | `trg_temizlik_ai` | `temizlik_kaydi` | `AFTER INSERT` | Temizlik `TAMAMLANDI` ise odayı `BOS`, `BAKIM_GEREKLI` ise `BAKIMDA` yapar (`DOLU` odaya dokunmaz). |
| 6 | `trg_rezervasyon_ai` | `rezervasyon` | `AFTER INSERT` | `islem_log` tablosuna `INSERT` kaydı (`yeni_deger` JSON, `USER()`) yazar. |
| 7 | `trg_rezervasyon_au` | `rezervasyon` | `AFTER UPDATE` | `islem_log` tablosuna `UPDATE` kaydı (`eski_deger` + `yeni_deger` JSON) yazar. |
| 8 | `trg_rezervasyon_ad` | `rezervasyon` | `AFTER DELETE` | `islem_log` tablosuna `DELETE` kaydı (`eski_deger` JSON) yazar. |
| 9 | `trg_odeme_ai` | `odeme` | `AFTER INSERT` | `islem_log` tablosuna ödeme `INSERT` kaydı yazar. |
| 10 | `trg_odeme_au` | `odeme` | `AFTER UPDATE` | `islem_log` tablosuna ödeme `UPDATE` kaydı yazar. |
| 11 | `trg_odeme_ad` | `odeme` | `AFTER DELETE` | `islem_log` tablosuna ödeme `DELETE` kaydı yazar. |
| 12 | `trg_sezon_fiyati_bi` | `sezon_fiyati` | `BEFORE INSERT` | Aynı oda tipinde çakışan sezon aralığını engeller (`50010`, bitiş tarihi dahil). |
| 13 | `trg_sezon_fiyati_bu` | `sezon_fiyati` | `BEFORE UPDATE` | Güncellemede (kendi satırı hariç) sezon çakışmasını engeller (`50010`). |
| 14 | `trg_konaklama_hizmeti_bi` | `konaklama_hizmeti` | `BEFORE INSERT` | Kapanmış bir konaklamaya sonradan ek hizmet eklenmesini engeller (`50020`). |

### MySQL `ERROR 1442` Hatasından Nasıl Kaçınıldı?
MySQL, bir trigger'ın **kendi bağlı olduğu tablo üzerinde** `INSERT`/`UPDATE`/`DELETE` yapmasına izin vermez (`ERROR 1442: Can't update table ... because it is already used by statement`). Tasarımımızda bu kurala kesin olarak uyulmuştur:
- `rezervasyon` trigger'ları kendi tablosundan yalnızca `SELECT` yapar, başka DML yapmaz.
- `konaklama` ve `temizlik_kaydi` trigger'ları yalnızca farklı bir tablo olan `oda` tablosunu günceller.
- Denetim trigger'ları yalnızca `islem_log` tablosuna yazar ve bağlı kullanıcıyı `CURRENT_USER()` (definer) yerine gerçek oturum kullanıcısını veren `USER()` ile kaydeder.

---

## 4. 4 Görünüm (View) ve Seed Verisi Özeti

### 4 Görünüm ve Kullanıldığı Ekranlar

| Görünüm (View) | Sağladığı Veri ve Hedef Ekran |
|---|---|
| `v_bugun_giris_cikis` | `CURDATE()` bazlı iki `UNION ALL` koluyla bugünkü beklenen giriş (`GIRIS`) ve çıkışları (`CIKIS`) listeler → **Resepsiyon "Bugün" ekranı** (`GET /api/resepsiyon/bugun`). |
| `v_oda_durum` | 20 odanın güncel durumunu, en son tamamlanan temizlik tarihini ve varsa içerideki aktif misafiri gösterir → **Resepsiyon "Oda Durum Panosu"** (`GET /api/odalar/durum`). |
| `v_rezervasyon_detay` | Rezervasyon, misafir, oda, oda tipi, `fn_oda_ucreti` tutarı ve varsa `konaklama_id` bilgilerini birleştirir → **Misafir "Rezervasyonlarım"** ve **Resepsiyon "Rezervasyonlar"** ekranları. |
| `v_misafir_gecmis` | Yalnızca kapanmış konaklamaların oda tutarı, ek hizmet toplamı ve ödenen tutarını sunar → **Misafir "Geçmiş Konaklamalarım"** ekranı (`GET /api/konaklamalar/gecmis`). |

### `05_seed.sql` Başlangıç Veri Sayıları
Seed verisi `RAND()` kullanmadan deterministik ve `CURDATE()`'e göre göreli üretilir; ayrıca **trigger'lar açıkken** yüklenir (seed'in kendisi çakışmasızlık testinden geçer). Sonda `TRUNCATE TABLE islem_log` ile seed gürültüsü temizlenir.

| Tablo | Adet | Not |
|---|---|---|
| `oda_tipi` | **3** | Standart (1500₺), Deluxe (2500₺), Suit (4000₺) |
| `oda` | **20** | 101–405 (`DOLU: 10`, `BOS: 8`, `BAKIMDA: 1`, `TEMIZLIKTE: 1`) |
| `sezon_fiyati` | **18** | 3 oda tipi × 3 yıl × 2 sezon (Yaz ×1.5, Yılbaşı ×2.0) |
| `ek_hizmet` | **5** | Kahvaltı, Spa, Otopark, Oda Servisi, Çamaşırhane |
| `personel` | **6** | 3 Resepsiyon, 2 Kat Görevlisi, 1 Yönetici |
| `misafir` | **50** | 45 TC + 5 Pasaport (`misafir01@ornek.com` … `misafir50@ornek.com`) |
| `kullanici` | **8** | `yonetici`, `resepsiyon1`, `resepsiyon2`, `misafir01`–`misafir05` (şifre: `Sifre123!`) |
| `rezervasyon` | **200** | `TAMAMLANDI: 128`, `ONAYLI: 47`, `IPTAL: 13`, `BEKLEMEDE: 12` |
| `konaklama` | **138** | 128 kapalı + 10 açık (4 bugün çıkış, 6 içeride) |
| `konaklama_hizmeti` | **144** | Konaklamalara bağlı kahvaltı, otopark ve spa kayıtları |
| `odeme` | **128** | Kapalı konaklamaların kesinleşmiş nakit/kart ödemeleri |
| `temizlik_kaydi` | **129** | 128 tamamlanan temizlik + 1 bakım kaydı (oda 18) |
| `islem_log` | **0** | Canlı işlemlerin net görülmesi için temizlenmiş |

---

## 5. Özel Hata Kodları Sözlüğü (`50001`–`50042`)

Tüm iş kuralı hataları `SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = <kod>` ile fırlatılır; Java katmanı eşlemeyi metne değil doğrudan `MYSQL_ERRNO` numarasına göre yapar.

| Hata Kodu | Sembolik Ad | HTTP | Hangi Senaryoda Fırlatılır? |
|---|---|---|---|
| `50001` | `ERR_CAKISMA` | 409 | Aynı oda için tarih aralığı başka bir aktif rezervasyonla çakışıyorsa. |
| `50002` | `ERR_GECERSIZ_TARIH` | 400 | Çıkış tarihi giriş tarihinden önce/eşit veya NULL ise. |
| `50003` | `ERR_KAPASITE_ASIMI` | 400 | Rezervasyondaki kişi sayısı oda tipinin kapasitesini aşıyorsa. |
| `50004` | `ERR_ODA_BULUNAMADI` | 404 | Rezervasyon kontrolünde verilen `oda_id` bulunamadıysa. |
| `50005` | `ERR_ODA_BAKIMDA` | 409 | `BAKIMDA` durumundaki odaya yeni rezervasyon yapılmaya çalışılırsa. |
| `50006` | `ERR_SURE_ASIMI` | 400 | Boş oda aramasında 30 geceden uzun aralık istenirse. |
| `50007` | `ERR_GECERSIZ_YIL` | 400 | Aylık raporda 2000–2100 dışı bir yıl verilirse. |
| `50008` | `ERR_IPTAL_GERI_ALINAMAZ` | 409 | `IPTAL` durumundaki bir rezervasyon tekrar başka duruma alınmaya çalışılırsa. |
| `50010` | `ERR_SEZON_CAKISMA` | 409 | Aynı oda tipinde mevcut bir sezonla çakışan sezon fiyatı eklenirse/güncellenirse. |
| `50020` | `ERR_KONAKLAMA_KAPALI` | 409 | Check-out yapılmış (kapanmış) konaklamaya ek hizmet eklenmeye çalışılırsa. |
| `50030` | `ERR_REZERVASYON_BULUNAMADI` | 404 | `sp_checkin` içinde verilen `rezervasyon_id` mevcut değilse. |
| `50031` | `ERR_REZERVASYON_ONAYSIZ` | 409 | `ONAYLI` olmayan (`BEKLEMEDE`/`IPTAL`/`TAMAMLANDI`) rezervasyona check-in denenirse. |
| `50032` | `ERR_CHECKIN_TARIHI` | 409 | Bugün, rezervasyonun `[giris_tarihi, cikis_tarihi)` aralığında değilse. |
| `50033` | `ERR_ZATEN_CHECKIN` | 409 | Aynı rezervasyon için daha önce check-in yapılmışsa. |
| `50034` | `ERR_ODA_HAZIR_DEGIL` | 409 | Check-in anında odanın fiziksel durumu `BOS` değilse (`DOLU`/`TEMIZLIKTE`/`BAKIMDA`). |
| `50040` | `ERR_KONAKLAMA_BULUNAMADI` | 404 | `sp_konaklama_tutar` veya `sp_checkout` içinde `konaklama_id` bulunamazsa. |
| `50041` | `ERR_ZATEN_CHECKOUT` | 409 | Daha önce çıkışı yapılmış konaklamaya tekrar `sp_checkout` çağrılırsa. |
| `50042` | `ERR_ODEME_TUTARI` | 409 | Check-out'ta gönderilen ödeme tutarı kalan borca tam eşit değilse (tüm işlem `ROLLBACK` edilir). |

> **Yerleşik MySQL kısıt kodları:** `1062` (UNIQUE → 409 `ERR_TEKRAR_KAYIT`), `1451` (FK RESTRICT silme → 409 `ERR_KAYIT_KULLANIMDA`), `1452` (FK ekleme → 400 `ERR_GECERSIZ_REFERANS`), `3819` (CHECK → 400 `ERR_KISIT_IHLALI`), `1406` (veri uzunluğu → 400 `ERR_DEGER_COK_UZUN`).

---

## 6. Sunumda Hocanın Sorabileceği 5 Kritik Soru ve Net Cevapları

### 1. "Bir misafir 12'sinde çıkarken başka biri 12'sinde aynı odaya girebilir mi? Çakışma koşulunuz nasıl çalışıyor?"
**Cevap:** Evet, girebilir. Tarih aralıklarını `[giris_tarihi, cikis_tarihi)` biçiminde **yarı-açık aralık** olarak tanımladık; çünkü otelde çıkış 11:00'de, yeni giriş 14:00'te yapılır. Çakışma koşulumuz `yeni_giris < mevcut_cikis AND yeni_cikis > mevcut_giris` şeklindedir (`<=` değil `<`). Örneğin mevcut rezervasyon `[10, 12)` ve yeni rezervasyon `[12, 14)` olduğunda `12 < 12` yanlış çıktığı için çakışma sayılmaz; ama `[11, 13)` çakışma sayılır ve `50001` ile engellenir.

### 2. "İki kişi aynı anda aynı odaya rezervasyon yapmaya çalışırsa yarış koşulu (race condition) olmaz mı?"
**Cevap:** Hayır. Çakışma kontrolünü Java yerine veritabanında `trg_rezervasyon_bi` → `sp_rezervasyon_kontrol` içinde yapıyoruz. Prosedür ilk adımda ilgili `oda` satırını `SELECT ... FOR UPDATE` ile kilitler. Böylece aynı odaya gelen iki eşzamanlı istek veritabanında sıraya girer; ilk işlem commit edilene kadar ikincisi bekler, ardından `FOR SHARE` kilitli okuma ile commit edilmiş satırı görüp `50001 ERR_CAKISMA` hatasıyla reddedilir.

### 3. "Check-out sırasında yanlış tutar girilirse oda durumu veya log tablosu yarım kalmaz mı?"
**Cevap:** Kalmaz. `sp_checkout` tüm adımları tek bir `START TRANSACTION` bloğunda yürütür. Adım 1'de konaklama kapatılıp trigger ile oda `TEMIZLIKTE` olsa ve Adım 2'de ödeme + `islem_log` satırı yazılsa bile, Adım 3'te tutar eşleşmezse `50042` fırlatılır. `EXIT HANDLER` anında `ROLLBACK` ve `RESIGNAL` çalıştırır. `islem_log` dahil tüm tablolar `InnoDB` olduğu için trigger'ın yaptığı oda güncellemesi de log satırı da tamamen geri alınır; oda `DOLU`, ödeme `0`, log farkı `0` kalır.

### 4. "Denetim loglarında (`islem_log`) neden `JSON_OBJECT` ve `USER()` kullandınız?"
**Cevap:** `JSON_OBJECT` ile her `INSERT`/`UPDATE`/`DELETE` anında satırın önceki ve sonraki alan değerlerini yapısal olarak saklıyoruz; yönetici ekranında eski→yeni farkı doğrudan nesne olarak gösterilebiliyor. Kullanıcı bilgisinde `CURRENT_USER()` yerine `USER()` seçtik çünkü trigger içinde `CURRENT_USER()` işlemi yapan oturumu değil trigger'ın `DEFINER` hesabını döndürür; `USER()` ise gerçek bağlı istemciyi (`otel_app@localhost`) kaydeder.

### 5. "3NF diyorsunuz ama `konaklama_hizmeti` tablosunda `birim_fiyat` sütunu var, `rezervasyon` tablosunda ise tutar yok — bu çelişki değil mi?"
**Cevap:** Hayır, ikisi de 3NF'nin doğru uygulamasıdır. `rezervasyon` tutarı mevcut oda tipi ve sezon fiyatlarından **her an türetilebilir** olduğu için tabloda saklanmaz (`fn_oda_ucreti` ile hesaplanır). Buna karşılık `konaklama_hizmeti.birim_fiyat`, `ek_hizmet.birim_fiyat`'a fonksiyonel bağımlı değildir; hizmetin *satıldığı andaki* tarihsel fiyatıdır. Yarın kahvaltı fiyatı 350₺'den 450₺'ye çıkarsa, dünkü misafirin faturasının değişmemesi için satış anındaki fiyatın o satırda saklanması zorunludur.
