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

### ER Diyagramları

- **Fiziksel / EER Diyagramı (MySQL Workbench):** [docs/er-diyagrami.png](./er-diyagrami.png)
- **Kavramsal Chen ER Diyagramı:** [docs/otel_chen-er-diyagrami.png](./otel_chen-er-diyagrami.png)

### 1NF → 2NF → 3NF Geçişi ve Fonksiyonel Bağımlılık (FD) Analizi (13 Tablo)

| # | Tablo | Birincil / Aday Anahtar(lar) | Temel Fonksiyonel Bağımlılıklar (FD) | 1NF → 2NF → 3NF Doğrulaması |
|---|---|---|---|---|
| 1 | `oda_tipi` | PK: `id` · CK: `tip_adi` | `id → {tip_adi, kapasite, aciklama, temel_fiyat}`; `tip_adi → {id, kapasite, aciklama, temel_fiyat}` | **1NF:** Atomik alanlar. **2NF:** Tek sütunlu PK, kısmi bağımlılık yok. **3NF:** Oda nitelikleri `oda`'dan ayrıldığı için geçişli bağımlılık yok. |
| 2 | `oda` | PK: `id` · CK: `oda_no` | `id → {oda_no, kat, oda_tipi_id, durum}`; `oda_no → {id, kat, oda_tipi_id, durum}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** `tip_adi`, `kapasite`, `temel_fiyat` burada tutulmaz (`oda_tipi_id → temel_fiyat` geçişliliği önlenir). |
| 3 | `sezon_fiyati` | PK: `id` | `id → {oda_tipi_id, sezon_adi, baslangic_tarihi, bitis_tarihi, gecelik_fiyat}` | **1NF:** Her dönem tek satır. **2NF:** Tek PK. **3NF:** Oda tipi detayları tekrarlanmaz; çakışma trigger ile engellenir. |
| 4 | `misafir` | PK: `id` · CK: `(kimlik_turu, kimlik_no)`, `eposta` | `id → tüm alanlar`; `(kimlik_turu, kimlik_no) → tüm alanlar`; `eposta → tüm alanlar` | **1NF:** Atomik iletişim/kimlik alanları. **2NF:** Bileşik CK'ya kısmi bağımlılık yok. **3NF:** Türetilmiş `yas` saklanmaz, geçişli bağımlılık yok. |
| 5 | `personel` | PK: `id` | `id → {ad, soyad, gorev, ise_giris_tarihi}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Giriş hesabı `kullanici` tablosuna ayrıldığı için gereksiz NULL ve geçişli bağımlılık yok. |
| 6 | `kullanici` | PK: `id` · CK: `kullanici_adi`, `misafir_id`, `personel_id` | `id → {kullanici_adi, sifre_hash, rol, misafir_id, personel_id, olusturma_zamani}`; `kullanici_adi → tüm alanlar` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** `misafir.eposta` veya `personel.ad` kopyalanmaz; ayrık bağ `ck_kullanici_baglanti` ile zorunlu kılınır. |
| 7 | `rezervasyon` | PK: `id` | `id → {misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum, olusturma_zamani}` | **1NF:** Tekrarlayan grup yok. **2NF:** Tek PK. **3NF:** Türetilmiş `gece_sayisi`/`toplam_tutar` saklanmaz (`fn_oda_ucreti`); misafir/oda alanları tekrarlanmaz. |
| 8 | `konaklama` | PK: `id` · CK: `rezervasyon_id` | `id → {rezervasyon_id, giris_zamani, cikis_zamani, giris_personel_id, cikis_personel_id}`; `rezervasyon_id → tüm alanlar` | **1NF:** Atomik zaman/personel alanları. **2NF:** Tek PK. **3NF:** Türetilmiş `durum` yok (`cikis_zamani IS NULL`); misafir/oda `rezervasyon` üzerinden gelir. |
| 9 | `ek_hizmet` | PK: `id` · CK: `hizmet_adi` | `id → {hizmet_adi, birim_fiyat}`; `hizmet_adi → {id, birim_fiyat}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Anahtar dışı alanlar yalnızca aday anahtara doğrudan bağlı. |
| 10 | `konaklama_hizmeti` | PK: `id` | `id → {konaklama_id, ek_hizmet_id, adet, birim_fiyat, tarih}` | **1NF:** Her ek hizmet alımı ayrı satır. **2NF:** Tek PK. **3NF:** `hizmet_adi` ve `satir_toplami` saklanmaz; `birim_fiyat` satış anındaki tarihsel fiyattır (`ek_hizmet.birim_fiyat`'a geçişli bağlı değildir). |
| 11 | `odeme` | PK: `id` | `id → {konaklama_id, tutar, odeme_turu, odeme_zamani}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Rezervasyon/misafir nitelikleri `konaklama` üzerinden gelir; geçişli bağımlılık yok. |
| 12 | `temizlik_kaydi` | PK: `id` | `id → {oda_id, personel_id, tarih, durum}` | **1NF:** Her temizlik/bakım kaydı tek atomik satır. **2NF:** Tek PK. **3NF:** Oda/personel detayları tekrarlanmaz. |
| 13 | `islem_log` | PK: `id` | `id → {tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici, uygulama_kullanici, uygulama_rol, islem_zamani}` | **1NF:** Her denetim kaydı tek satır (`eski_deger`/`yeni_deger` değişmez JSON anlık görüntüsü). **2NF:** Tek PK. **3NF:** Olay anı tarihsel bağlamı doğrudan `id`'ye bağlı, geçişli bağımlılık yok. |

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


---

# Faz 2 — Backend & REST API Mimarisi

Bu bölüm, **Spring Boot 3.5 (Java 21)** tabanlı backend katmanının (`backend/src/main/java/com/otel/...`) mimari kararlarını, güvenlik akışını, veritabanı hata eşleme mekanizmasını, transaction sınırlarını ve asenkron e-posta bildirimini sözlü savunmada net biçimde anlatmak için hazırlanmıştır. Tüm **A1–A3 (Kimlik)**, **B1–B7 (Misafir)**, **C1–C13 (Resepsiyon)**, **D1–D8 (Yönetici)** uç noktaları ile **Mailpit e-posta servisi** toplam **62 test (35 unit + 27 entegrasyon)** ile `otel_db_test` üzerinde doğrulanmıştır.

---

## 1. Katmanlı Mimari (Controller → Service → DAO/JDBC)

Backend kesin sorumluluk sınırlarına sahip üç ana katmandan oluşur:

| Katman | Paket | Sorumluluğu | Yapmadıkları |
|---|---|---|---|
| **Controller** | `controller/`, `controller/admin/` | HTTP isteğini karşılar, `@Valid` ile DTO doğrulamasını tetikler, `@PreAuthorize` ile rol kontrolü yapar, `@AuthenticationPrincipal AppPrincipal` bilgisini alıp **tek bir** servis metodunu çağırır ve `ResponseEntity<*Dto>` döner. | İş kuralı, `if/else` akış kontrolü, DAO/SQL çağrısı veya `try/catch` içermez. |
| **Service** | `service/`, `service/admin/` | İş kurallarını (yaş ≥ 18, geçmişe rezervasyon yasağı K13, iptal sahiplik/tarih kuralları K14, kat görevlisi kontrolü C11), transaction sınırlarını (`@Transactional` / `NOT_SUPPORTED`) ve uygulama olaylarını (`RezervasyonOnaylandiEvent`) yönetir. | HTTP kavramı (`ResponseEntity`, `HttpServletRequest`) ve SQL cümlesi içermez. |
| **DAO (JDBC)** | `dao/` | `JdbcTemplate` ve `SimpleJdbcCall` ile tüm tablo CRUD işlemlerini, görünüm (`v_*`) okumalarını, fonksiyon (`fn_oda_ucreti`) ve saklı yordam (`sp_*`) çağrılarını yürütür; `ResultSet`'i doğrudan Java `record` DTO'larına eşler. | İş kuralı ve rol kontrolü yapmaz. |

### Neden ORM/Hibernate Yerine Saf JDBC (`JdbcTemplate` / `SimpleJdbcCall`) Seçildi?
1. **Trigger ve SP ile Tam Uyum:** Projemizde çakışma, kapasite, oda durumu geçişleri ve denetim logları MySQL trigger/SP katmanındadır. Hibernate'in birinci seviye önbelleği (persistence context) ve kirli-kontrol (dirty checking) mekanizması, bir trigger'ın veya `sp_checkout`'un veritabanında değiştirdiği satırla çelişip bayat veri okuyabilir ya da eski `oda.durum` değerini geri yazabilir. Saf JDBC ile her sorgu doğrudan veritabanının güncel durumunu okur/yazar.
2. **OUT Parametreli Prosedürlerde Kararlılık:** `sp_checkin`, `sp_konaklama_tutar` ve `sp_checkout` gibi `OUT` parametreli saklı yordamlar Spring Data `@Procedure` yerine `SimpleJdbcCall` + `.withoutProcedureColumnMetaDataAccess()` + açık `declareParameters(...)` ile deterministik biçimde çağrılır.
3. **Şeffaf SQL ve Sıfır Sihir:** `ddl-auto: none` ve `open-in-view: false` ayarlarıyla Hibernate şemaya dokunmaz; her uç noktanın veritabanında tam olarak hangi SQL'i çalıştırdığı tek bakışta okunabilir.

### SQL Injection Koruması ve DTO Ayrımı
- **Parametreli Sorgular:** Tüm SQL cümleleri DAO sınıflarında `private static final String` sabitleri olarak tanımlanır ve kullanıcıdan gelen her değer yalnızca `?` yer tutucularıyla (`PreparedStatement` / `Types.*`) bağlanır. String birleştirmeyle SQL kurulmaz; dolayısıyla SQL Injection mümkün değildir.
- **DTO Ayrımı (Java `record`):** İstekler `dto/request/*` (Bean Validation anotasyonlarıyla: `@NotBlank`, `@Min`, `@DecimalMin`, `@Pattern`), yanıtlar ise `dto/response/*` altında değişmez (immutable) Java `record` sınıflarıdır. Veritabanı satırları veya parola özeti (`sifre_hash`) hiçbir zaman doğrudan JSON olarak dışarı sızdırılmaz; alan adları `SPEC.md §6.6` ve `frontend/src/api/types.ts` ile birebir eşleşir.

---

## 2. Güvenlik ve JWT Akışı

Sistem **tamamen durumsuz (stateless)** bir güvenlik mimarisi kullanır: sunucu tarafında `HttpSession` açılmaz (`SessionCreationPolicy.STATELESS`), CSRF devre dışıdır ve her korumalı istek `Authorization: Bearer <token>` başlığıyla doğrulanır.

### İstek Doğrulama Sırası (`SecurityConfig` → `JwtAuthFilter` → `JwtService`)
1. **`SecurityConfig`:** Yalnızca `/api/auth/register`, `/api/auth/login`, Swagger (`/swagger-ui/**`, `/v3/api-docs/**`) ve `/actuator/health` uç noktalarına `permitAll` verir; geri kalan tüm uç noktalar `authenticated()` zorunluluğundadır. `@EnableMethodSecurity` ile metot düzeyinde `@PreAuthorize` aktiftir.
2. **`JwtAuthFilter` (`OncePerRequestFilter`):** `UsernamePasswordAuthenticationFilter` öncesinde çalışır. `Bearer ` token'ı çıkarır ve `JwtService.parseAndValidate(token)` ile **HS256** imzasını ve son kullanma süresini (480 dk) doğrular.
   - Geçerliyse token içindeki claim'lerden `AppPrincipal(id, kullaniciAdi, rol, misafirId, personelId, adSoyad)` nesnesini oluşturur, `ROLE_<rol>` yetkisiyle `SecurityContextHolder`'a yerleştirir ve MDC'ye `user` ile `rol` alanlarını yazar.
   - Token yoksa, bozuksa veya süresi dolmuşsa `RestAuthEntryPoint` devreye girer; `event=JWT_REJECTED` loguyla standart **401 `ERR_KIMLIK`** JSON yanıtı döner.
3. **`BCryptPasswordEncoder(10)`:** Parolalar veritabanında asla düz metin saklanmaz; kayıt (`register`) ve personel hesabı oluşturmada BCrypt (cost=10) ile özetlenir, girişte `passwordEncoder.matches(...)` ile doğrulanır.

### 3 Rol ve IDOR (Yetkisiz Kayıt Erişimi) Engeli
- **Rol Koruması:** Her controller metodunda açık `@PreAuthorize` bulunur:
  - `MISAFIR`: B1–B7 + C3 (kendi rezervasyonu)
  - `RESEPSIYON`: B1–B3, B6, C1–C13
  - `YONETICI`: Resepsiyon yetkileri + D1–D8 (`/api/admin/**`)
  - Yetkisiz rol denemesinde `RestAccessDeniedHandler` veya `GlobalExceptionHandler` **`403 ERR_YETKISIZ`** döner ve `event=ACCESS_DENIED` loglar.
- **IDOR Engeli (`misafirId` / `personelId` Claim'i):** İstemci istek gövdesinde veya URL'de kendi `misafirId` ya da `personelId` değerini **asla göndermez**. Rezervasyon oluşturma (`B4`), rezervasyonlarım (`B5`), geçmiş konaklamalar (`B7`) ve check-in/out (`C5`/`C9`) işlemlerinde kimlik doğrudan JWT'den çözülen `AppPrincipal` üzerinden alınır. Bir misafir başkasının rezervasyonunu görüntülemeye (`C3`) veya iptal etmeye (`B6`) kalkışırsa servis katmanı `principal.misafirId().equals(existing.misafirId())` kontrolüyle `AccessDeniedException` (403) fırlatır.

---

## 3. Hata Yönetimi (`SqlErrorTranslator` & `GlobalExceptionHandler`)

Tüm 4xx ve 5xx hataları istemciye tek ve öngörülebilir bir `ApiError` JSON yapısında döner:
`{ timestamp, status, kod, mesaj, detay, path, alanHatalari }`.

### Veritabanı Hatalarının Tek Merkezden Çevrimi
1. **`SqlErrorTranslator`:** Spring'in fırlattığı `DataAccessException` / `PersistenceException` istisnasının `getCause()` zincirini dolaşarak alttaki `java.sql.SQLException` nesnesini bulur.
   - `SQLState == "45000"` ise `SQLException.getErrorCode()` (`MYSQL_ERRNO`: `50001`–`50042`) değerini `ErrorCode.fromErrno(errno)` ile eşler ve `MESSAGE_TEXT` içindeki `": "` sonrasını `detay` olarak ayıklar. Eşleme metne değil sayısal hata koduna dayanır.
   - Standart MySQL kısıt hatalarını da aynı merkezde çevirir: `1062` → **409 `ERR_TEKRAR_KAYIT`**, `1451` → **409 `ERR_KAYIT_KULLANIMDA`**, `1452` → **400 `ERR_GECERSIZ_REFERANS`**, `3819` → **400 `ERR_KISIT_IHLALI`**, `1406` → **400 `ERR_DEGER_COK_UZUN`**.
2. **`GlobalExceptionHandler` (`@RestControllerAdvice`):**
   - Bean Validation (`MethodArgumentNotValidException`) ve servis alan doğrulamaları (`FieldValidationException`) → **400 `ERR_DOGRULAMA`** + dolu `alanHatalari` listesi (`event=VALIDATION_FAILED`).
   - `BusinessException` / `NotFoundException` / `AccessDeniedException` → ilgili HTTP kodu (400/403/404/409).
   - Veritabanı iş kuralı hataları → `event=DB_RULE_BLOCKED` (`WARN`) + HTTP 400/404/409; kısıt hataları → `event=DB_CONSTRAINT` (`WARN`).
   - Beklenmeyen hatalar → `event=UNEXPECTED_ERROR` (`ERROR`, stack trace yalnız sunucu logunda) + istemciye detay sızdırmadan **500 `ERR_SUNUCU`**.

### `RequestIdFilter` ve Yapısal MDC Loglama
- `RequestIdFilter` (`@Order(Ordered.HIGHEST_PRECEDENCE)`) her HTTP isteğinde gelen `X-Request-Id` başlığını alır (yoksa 8 karakterlik UUID üretir), `MDC.put("traceId", ...)` ile bağlama koyar ve yanıta `X-Request-Id` başlığı olarak ekler.
- `JwtAuthFilter` aynı MDC'ye `user` ve `rol` ekler; yanıt bittiğinde `finally` bloğu `event=REQ_DONE method=... path=... status=... ms=...` satırını basar ve `MDC.clear()` ile temizler. Böylece bir isteğin tüm log satırları (HTTP, TX, DB hatası, hatta asenkron mail) tek `traceId` üzerinden uçtan uca izlenebilir.

---

## 4. Transaction ve Asenkron E-posta (`@Transactional(NOT_SUPPORTED)` & Mailpit)

### `sp_checkin` ve `sp_checkout` Neden `@Transactional(propagation = Propagation.NOT_SUPPORTED)` Kullanır?
- `sp_checkin` ve `sp_checkout` saklı yordamları kendi `START TRANSACTION / COMMIT / ROLLBACK` yaşam döngülerini MySQL içinde yönetir.
- MySQL'de açık bir dış transaction varken `START TRANSACTION` çalıştırmak, **dış transaction'ı örtük olarak (implicit) `COMMIT` eder** ve atomikliği bozar.
- Bu nedenle `KonaklamaService` sınıf düzeyinde `@Transactional` taşımaz; `checkin` ve `checkout` metotları `@Transactional(propagation = Propagation.NOT_SUPPORTED)` ile işaretlenir. Böylece Spring bu çağrılar için ayrı bir transaction açmaz, kontrolü tamamen saklı yordama bırakır.
- Ayrıca bu metotlar çağrı öncesi `event=TX_BEGIN`, başarıda `event=TX_COMMIT`, `DataAccessException` yakalandığında ise `SqlErrorTranslator` ile kodu çözüp `event=TX_ROLLBACK` logladıktan sonra istisnayı yeniden fırlatır.

### Asenkron E-posta Bildirimi ve Hata İzolasyonu (`Mailpit`)
1. **Olay Yayımlama:** Resepsiyon bir rezervasyonu onayladığında (`PUT /api/rezervasyonlar/{id}/onayla`), `RezervasyonService.approve` (`@Transactional`) veritabanını `ONAYLI` yaptıktan sonra `ApplicationEventPublisher` ile `RezervasyonOnaylandiEvent(rezervasyonId)` yayımlar.
2. **`AFTER_COMMIT` + `@Async` Dinleyici:** `RezervasyonMailListener`, `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` ve `@Async` anotasyonlarına sahiptir. Bu iki anotasyon birlikte iki garanti verir:
   - Onay transaction'ı veritabanında **kesin olarak `COMMIT` edilmeden** e-posta tetiklenmez (rollback olursa hayalet mail gitmez).
   - E-posta gönderimi ayrı bir iş parçacığında (`mail-async-*`) çalışır; HTTP yanıtını geciktirmez.
3. **MDC Kopyalama (`AsyncConfig`):** `ThreadPoolTaskExecutor` üzerine eklenen `TaskDecorator`, ana istek iş parçacığındaki MDC haritasını (`traceId`, `user`, `rol`) asenkron iş parçacığına kopyalar ve iş bitiminde `MDC.clear()` yapar.
4. **SMTP Hata Koruması:** `MailService.onayMailiGonder`, `v_rezervasyon_detay` görünümünden Türkçe HTML içeriği (GG.AA.YYYY tarih, `tr-TR` ₺ tutar, giriş/çıkış saatleri) oluşturup yerel **Mailpit** (`localhost:1025`) üzerinden gönderir. Başarıda maskeli adresle (`m***@ornek.com`) `event=MAIL_SENT` loglar; SMTP kapalı olsa bile `try/catch` istisnayı yutar ve yalnızca `event=MAIL_FAILED` (`ERROR`) loglar — veritabanındaki onay işlemi asla etkilenmez. Test profilinde (`application-test.yml`) `app.mail.enabled=false` olarak kapalıdır.

---

## 5. Sunumda Hocanın Sorabileceği 5 Backend Sorusu ve Net Cevapları

### 1. "Neden Session yerine Stateless JWT kullandınız? Bir misafir başka bir misafirin rezervasyonunu iptal etmeye çalışırsa ne olur?"
**Cevap:** REST API ile React SPA'yı birbirinden bağımsız tutmak ve sunucu belleğinde oturum durumu tutmamak için stateless HS256 JWT kullandık. Her istekte `JwtAuthFilter` token'ı doğrulayıp `AppPrincipal` içindeki `misafirId` ve `rol` bilgilerini güvenlik bağlamına yazar. İstek gövdesinden `misafirId` alınmaz; `misafir02` başkasının rezervasyonunu iptal etmeye (`PUT /api/rezervasyonlar/{id}/iptal`) çalıştığında `RezervasyonService` sahip kontrolünden geçemez, `AccessDeniedException` fırlatılır ve istemciye `403 ERR_YETKISIZ` döner.

### 2. "Projede Spring Data JPA varken neden DAO katmanında `JdbcTemplate` ve `SimpleJdbcCall` kullandınız?"
**Cevap:** Bu bir veritabanı yönetim sistemleri projesi; iş kurallarının ve hesaplamaların tek doğruluk kaynağı MySQL trigger, fonksiyon, view ve saklı yordamlarıdır. Saf JDBC ile hem `sp_bos_odalar`, `sp_konaklama_tutar`, `sp_checkin`, `sp_checkout`, `sp_aylik_rapor` ve `v_*` görünümlerini doğrudan, ek soyutlama veya önbellek bayatlaması riski olmadan çağırıyoruz, hem de tüm sorgular `?` parametreli `PreparedStatement` ile SQL Injection'a karşı tamamen korunuyor.

### 3. "`KonaklamaService.checkout` metodunda neden `@Transactional(propagation = Propagation.NOT_SUPPORTED)` kullandınız?"
**Cevap:** Çünkü `sp_checkout` saklı yordamı kendi içinde `START TRANSACTION`, `COMMIT` ve hata anında `ROLLBACK` yönetiyor. Eğer Spring dışarıda bir transaction açsaydı, MySQL `START TRANSACTION` gördüğü anda dış transaction'ı örtük olarak `COMMIT` ederdi ve transaction sınırı bozulurdu. `NOT_SUPPORTED` ile Spring'in bu metot için transaction açmamasını garanti edip atomikliği doğrudan veritabanı prosedürüne bırakıyoruz.

### 4. "Rezervasyon onayında e-posta göndermek için neden `@TransactionalEventListener(AFTER_COMMIT)` ve `@Async` kullandınız? Mailpit kapalıysa onay iptal olur mu?"
**Cevap:** Onay işlemi başarısız olup rollback olursa misafire yanlışlıkla "onaylandı" maili gitmemesi için `AFTER_COMMIT` kullandık; SMTP gecikmesi resepsiyon ekranını kilitlemesin diye `@Async` ile arka plana aldık. `MailService` içindeki `try/catch` tüm SMTP hatalarını yakalayıp yalnızca `event=MAIL_FAILED` loglar ve yeniden fırlatmaz; dolayısıyla Mailpit kapalı olsa bile rezervasyon veritabanında `ONAYLI` olarak kalır (`MailIT` ile doğrulandı).

### 5. "MySQL'den gelen `50001` veya `50042` hata kodları kullanıcıya anlaşılır Türkçe mesaja nasıl dönüşüyor?"
**Cevap:** Controller veya servislerde tek tek `try/catch` yazmıyoruz. Veritabanından fırlatılan `SQLException` tek merkezde `GlobalExceptionHandler` → `SqlErrorTranslator` bileşenine düşer. Çevirmen `SQLState == "45000"` gördüğünde hata mesajı metnine değil doğrudan sayısal `MYSQL_ERRNO` koduna bakar (`50001` → `409 ERR_CAKISMA`, `50042` → `409 ERR_ODEME_TUTARI`, `1451` → `409 ERR_KAYIT_KULLANIMDA`) ve `ErrorCode` enum'undaki Türkçe mesajla standart `ApiError` JSON yanıtını üretir.


---

# Faz 3 & Faz 4 Özeti — Frontend, Recharts, Performans ve Postman

Bu bölüm, **React 18 + Vite 6 + TypeScript 5 + Tailwind CSS 3** tabanlı kullanıcı arayüzünü, **Recharts** grafik ekranını, **MySQL `EXPLAIN ANALYZE`** indeks kanıtlarını ve **Postman v2.1** test koleksiyonunu tek çatı altında özetler.

---

## 1. Frontend Mimarisi (`frontend/src/`)

Frontend, backend ile `SPEC.md §6.6` sözleşmesi üzerinden tip güvenli biçimde haberleşen, üç rollü bir Tek Sayfa Uygulamasıdır (SPA):

- **Sözleşme ve Yardımcılar (`api/types.ts`, `lib/labels.ts`, `lib/format.ts`):**
  - `types.ts`, backend'in Java `record` DTO'larıyla birebir aynı alan adlarını taşır; alan uyuşmazlıkları derleme anında TypeScript (`tsc --noEmit`) tarafından yakalanır.
  - `labels.ts` tüm enum değerlerini (`BEKLEMEDE`, `TEMIZLIKTE`, `BAKIM_GEREKLI` vb.) tek merkezden Türkçe etiket ve rozet renklerine çevirir.
  - `format.ts` tarihleri `GG.AA.YYYY` biçiminde, tutarları ise `tr-TR` para birimi (`₺`) olarak gösterir.
- **API İstemcisi ve Interceptor (`api/client.ts`):**
  - Tek bir `axios` örneği (`VITE_API_BASE_URL`, varsayılan `http://localhost:8080`) tüm rol API modülleri (`authApi.ts`, `misafirApi.ts`, `resepsiyonApi.ts`, `yoneticiApi.ts`) tarafından paylaşılır.
  - **Request Interceptor:** `localStorage` (`otel_token`) içindeki JWT'yi her isteğe otomatik olarak `Authorization: Bearer <token>` başlığıyla ekler.
  - **Response Interceptor:** Backend'in standart `ApiError` (`kod`, `mesaj`, `detay`, `alanHatalari`) yanıtını `ApiClientError` nesnesine sarar; `ErrorBox` bileşeni hem genel iş kuralı mesajını hem de alan bazlı doğrulama hatalarını kullanıcıya Türkçe gösterir.
  - **401 Oturum Yönetimi:** Login isteği dışındaki herhangi bir çağrı `401` dönerse `otel_token` ve `otel_kullanici` temizlenir, `otel:unauthorized` olayı yayımlanır ve kullanıcı `/login` ekranına yönlendirilir.
- **Oturum ve Rol Koruması (`auth/AuthContext.tsx`, `auth/ProtectedRoute.tsx`, `components/AppLayout.tsx`):**
  - `AuthContext` uygulama açılışında kayıtlı token varsa `GET /api/auth/me` ile oturumu doğrular.
  - `ProtectedRoute`, `allowedRoles` listesiyle yetkisiz rolleri kendi ana sayfasına yönlendirir; `AppLayout` navigasyon menüsünü aktif kullanıcının rolüne göre dinamik oluşturur.
- **Veri Yönetimi:** `@tanstack/react-query` (`useQuery` / `useMutation`) ile önbellekleme, yükleme durumları ve mutasyon sonrası ilgili sorguların geçersiz kılınması (`invalidateQueries`) yönetilir; bildirimler `react-hot-toast` ile gösterilir.

### 3 Rolün Ekran Akışları

| Rol | Rotalar | Ekranlar ve Temel İşlevler |
|---|---|---|
| **Genel (Anonim)** | `/login`, `/register` | `LoginPage` (`kullaniciAdi` + şifre girişi, rolüne göre otomatik yönlendirme), `RegisterPage` (misafir kaydı, ≥ 18 yaş ve TC/Pasaport doğrulama hatalarının alan bazlı gösterimi). |
| **Misafir** | `/misafir/ara`, `/misafir/rezervasyonlarim`, `/misafir/gecmis` | `OdaAraPage` (B1–B4: tarih/oda tipi/kişi filtresiyle müsait oda arama, `fn_oda_ucreti` fiyat teklifi ve tek tıkla rezervasyon), `RezervasyonlarimPage` (B5–B6: aktif/geçmiş rezervasyonlar ve iptal), `GecmisPage` (B7: tamamlanan konaklama fatura özetleri). |
| **Resepsiyon** | `/resepsiyon/bugun`, `/resepsiyon/rezervasyonlar`, `/resepsiyon/konaklama/:id`, `/resepsiyon/odalar` | `BugunPage` (C1: bugünkü giriş/çıkış hareketleri, hızlı check-in/out), `RezervasyonlarPage` (C2–C4, B6: durum filtresi, onaylama — Mailpit tetikler — ve iptal), `KonaklamaPage` (C6–C9, C13: anlık hesap özeti, ek hizmet ekleme, atomik check-out ve hatalı tutarda `409 ERR_ODEME_TUTARI` gösterimi), `OdaDurumPage` (C10–C12: 20 odalık durum panosu ve kat görevlisi seçerek temizlik/bakım bildirimi). |
| **Yönetici** | `/yonetici/raporlar`, `/yonetici/odalar`, `/yonetici/oda-tipleri`, `/yonetici/sezon-fiyatlari`, `/yonetici/ek-hizmetler`, `/yonetici/personel`, `/yonetici/islem-loglari` (+ tüm Resepsiyon ekranları) | `RaporlarPage` (D7 + Recharts grafikleri), `OdalarPage` & `OdaTipleriPage` (D1–D3: CRUD + `BOS ↔ BAKIMDA` geçişi, `1451`/`1062` hata gösterimi), `SezonFiyatlariPage` (D4: çakışmada `50010 ERR_SEZON_CAKISMA`), `EkHizmetlerPage` (D5), `PersonelPage` (D6: personel ve opsiyonel giriş hesabı yönetimi), `IslemLogPage` (D8: tablo filtresi ve `eskiDeger → yeniDeger` JSON farkı). |

### Recharts Raporlama Ekranı (`RaporlarPage.tsx`)
- `GET /api/admin/raporlar/aylik?yil=YYYY` uç noktasından (`sp_aylik_rapor`) gelen 12 aylık veriyi doğrudan görselleştirir; frontend tarafında doluluk veya gelir hesabı yapılmaz.
- Üstte yıllık özet kartları (Toplam Gelir, Ödeme Adedi, Toplam Dolu Gece, Ortalama Doluluk), ortada `ResponsiveContainer` içinde **Grafik 1 (`BarChart` — Aylık Doluluk Oranı `%`)** ve **Grafik 2 (`LineChart` — Aylık Gelir `₺`)**, altta 12 satırlık detay tablosu bulunur.
- `vite.config.ts` içindeki `manualChunks: { recharts: ['recharts'] }` ayarıyla grafik kütüphanesi ayrı bir chunk olarak paketlenerek ana bundle boyutu küçük tutulmuştur.

---

## 2. Veritabanı Performans Kanıtları (`docs/PERFORMANS.md`)

**MySQL 8.4.11** üzerinde (`otel_db_test` ve Q5–Q6 için yerel `otel_db`) mevcut şemayı bozmadan varsayılan indeksli plan ile `IGNORE INDEX` planı karşılaştırılmıştır:

| Sorgu | İndeks | İndeksli Plan → İndekssiz Plan | Maliyet Düşüşü | Taranan Satır | Hızlanma |
|---|---|---|---|---|---|
| **Q1** Oda çakışma (`rezervasyon`) | `idx_rez_oda_tarih` | `Index range scan` + ICP → `Table scan` | `3.86` → `20.00` (**5.2×**) | `1` → `206` | **3.6×** |
| **Q2** Sezon fiyatı (`sezon_fiyati`) | `idx_sezon_tip_tarih` | `Index range scan (reverse)` (Sort yok) → `Table scan` + `Sort` | `1.61` → `2.05` (**1.3×**) | `1` → `18` | **1.9×** |
| **Q3** Misafir listesi (`rezervasyon`) | `fk_rezervasyon_misafir` | `Index lookup` → `Table scan` | `0.93` → `20.90` (**22.5×**) | `9` → `206` | **4.0×** |
| **Q4a** Log tablo+kayıt (`islem_log`) | `idx_log_tablo_kayit` | `Index lookup` → `Table scan` | `0.35` → `2.05` (**5.9×**) | `1` → `18` | **1.7×** |
| **Q4b** Log zaman sırası (`islem_log`) | `idx_log_zaman` | `Index range scan (reverse)` (Sort yok) → `Table scan` + `Sort` | `0.71` → `0.85` (**1.2×**) | `0` → `18` | **2.7×** |
| **Q5** Oda numarası (`oda.oda_no`) | `uq_oda_oda_no` | `const` (`Rows fetched before execution`) → `Table scan` | `0.00` → `2.25` | `1` → `20` | **253.6×** |
| **Q6** Misafir e-posta (`misafir.eposta`) | `uq_misafir_eposta` | `const` (`Rows fetched before execution`) → `Table scan` | `0.00` → `5.25` | `1` → `50` | **664.3×** |

- Ham `EXPLAIN ANALYZE` çıktıları [docs/PERFORMANS.md](./PERFORMANS.md) dosyasında yer alır. Küçük örnek veride dahi maliyet ve satır sayısı düşüşü belirgindir; büyük üretim verisinde `O(log n)` B-Tree araması `O(n)` tam tablo taramasına kıyasla katlanarak avantaj sağlar.

---

## 3. Postman v2.1 Koleksiyonu (`docs/otel-api.postman_collection.json`)

- `SPEC.md §6.6` sözleşmesindeki tüm uç noktaları **4 klasör ve 50 istek** halinde kapsar: **Auth (A1–A3)**, **Misafir (B1–B7 + çakışma `409 ERR_CAKISMA` demosu)**, **Resepsiyon (C1–C13 + eksik ödeme `409 ERR_ODEME_TUTARI` ROLLBACK demosu)** ve **Yönetici (D1–D8 tam CRUD + rapor + log)**.
- Koleksiyon değişkenleri: `baseUrl` (`http://localhost:8080`), `token` (otomatik dolar) ve örnek kimlik değişkenleri (`odaId`, `rezervasyonId`, `konaklamaId`, `yil` vb.).
- **Otomatik JWT ve `pm.test(...)` Doğrulama Scriptleri:** `Auth` giriş istekleri (`misafir01`, `resepsiyon1`, `yonetici`), `B2` müsait oda arama, `B4` rezervasyon oluşturma ve `409 ERR_CAKISMA` çakışma demosu, `C5` check-in, `C9` doğru check-out ve `409 ERR_ODEME_TUTARI` ROLLBACK demosu üzerinde durum kodu ve hata kodu (`kod`) doğrulayan `pm.test(...)` scriptleri bulunur; girişte dönen JWT otomatik olarak `token` değişkenine kaydedilir.

---

# Hocanın Tahtada Sorabileceği 15 Kritik Soru ve Net Cevapları

### Veritabanı (1–5)

**1. Tasarımınızın 3NF olduğunu nasıl kanıtlıyorsunuz? `rezervasyon` tablosunda tutar yokken `konaklama_hizmeti` tablosunda neden `birim_fiyat` var?**
- Tüm 13 tabloda tek sütunlu yapay birincil anahtar (`id`) bulunduğu için kısmi bağımlılık (2NF ihlali) yoktur; alanlar atomiktir (1NF) ve anahtar dışı sütunlar arasında geçişli bağımlılık bulunmaz (3NF). Rezervasyon tutarı mevcut sezon ve temel fiyatlardan her an türetilebildiği için tabloda saklanmaz (`fn_oda_ucreti` hesaplar). `konaklama_hizmeti.birim_fiyat` ise güncel katalog fiyatına değil, hizmetin *satıldığı ana* ait tarihsel fiyata karşılık gelir (fatura satırı ilkesi); katalog fiyatı sonradan artsa bile dünkü konaklamanın borcu değişmez.

**2. Aynı odaya aynı anda iki kişi rezervasyon yaparsa veya biri 12'sinde çıkıp diğeri 12'sinde girerse çakışma trigger'ı nasıl davranır?**
- Aralıklar `[giris_tarihi, cikis_tarihi)` yarı-açık tanımlıdır (`yeni_giris < mevcut_cikis AND yeni_cikis > mevcut_giris`); dolayısıyla 12'sinde çıkış ile 12'sinde yeni giriş çakışma sayılmaz. Eşzamanlı iki istek geldiğinde `trg_rezervasyon_bi` → `sp_rezervasyon_kontrol` önce `oda` satırını `SELECT ... FOR UPDATE` ile kilitler ve iki isteği sıraya sokar; ilk işlem commit edildikten sonra ikinci işlem `FOR SHARE` kilitli okuma ile çakışmayı görüp `50001 ERR_CAKISMA` ile reddedilir.

**3. `sp_checkout` sırasında yanlış ödeme tutarı gönderilirse oda durumu (`TEMIZLIKTE`) veya `islem_log` kaydı yarım kalır mı?**
- Hayır. `sp_checkout` tüm adımları tek `START TRANSACTION` bloğunda çalıştırır ve başında `DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;` tanımlar. Ödeme tutarı kalan borca tam eşit değilse `50042 ERR_ODEME_TUTARI` fırlatılır; handler hem `konaklama` kapanışını, hem `trg_konaklama_au`'nun odayı `TEMIZLIKTE` yapmasını, hem `odeme` satırını hem de `islem_log` kaydını tek seferde `ROLLBACK` ile geri alır (`islem_log` dahil tüm tablolar `InnoDB`'dir).

**4. İki farklı sezona yayılan bir rezervasyonun (ör. Yılbaşı + Standart dönem) oda ücreti nasıl hesaplanıyor?**
- `fn_oda_ucreti(oda_tipi_id, giris, cikis)` fonksiyonu `WITH RECURSIVE geceler` CTE'si ile `[giris, cikis)` aralığındaki her geceyi ayrı satır üretir. Her gece için `sezon_fiyati` tablosunda eşleşen dönem fiyatını arar, yoksa `COALESCE` ile `oda_tipi.temel_fiyat` değerine düşer ve tüm geceleri toplar.

**5. İndekslerin gerçekten işe yaradığını nasıl doğruladınız? `EXPLAIN ANALYZE` ne gösterdi?**
- `otel_db_test` üzerinde (MySQL 8.4.11) mevcut şemayı değiştirmeden indeksli planı `IGNORE INDEX` ile karşılaştırdık (`docs/PERFORMANS.md`). Örneğin çakışma sorgusunda `idx_rez_oda_tarih` ile `Table scan (rows=206, cost=20.00)` yerine `Index range scan + ICP (rows=1, cost=3.86)` çalıştı (**5.2×** maliyet düşüşü, **3.6×** hızlanma); sezon ve log zaman sorgularında ise ters yönlü indeks taraması (`reverse`) ile `Sort` aşaması tamamen ortadan kalktı.

### Backend (6–11)

**6. Neden Hibernate/JPA yerine `@Repository` + `JdbcTemplate` ve `SimpleJdbcCall` kullandınız? SQL Injection riski yok mu?**
- İş kuralları, oda durum geçişleri ve loglar MySQL trigger ve saklı yordamlarında çalıştığı için Hibernate'in 1. seviye önbelleği ve dirty-checking mekanizması veritabanındaki gerçek durumla çelişebilirdi. Saf JDBC ile her sorgu şeffaftır ve `OUT` parametreli prosedürler (`sp_checkin`, `sp_konaklama_tutar`, `sp_checkout`) deterministik çağrılır. Tüm SQL cümleleri `?` parametreli `PreparedStatement` ile bağlandığı için SQL Injection mümkün değildir.

**7. Neden sunucu oturumu (HttpSession) yerine Stateless JWT kullandınız? İstek yaşam döngüsü nasıl işler?**
- React SPA ile REST API'yi gevşek bağlı ve ölçeklenebilir tutmak için `SessionCreationPolicy.STATELESS` seçtik. Her korumalı istekte `JwtAuthFilter`, `Authorization: Bearer <token>` başlığındaki HS256 imzasını ve süresini `JwtService` ile doğrular, `AppPrincipal` nesnesini `ROLE_<rol>` yetkisiyle `SecurityContextHolder`'a koyar; controller üzerindeki `@PreAuthorize` rol kontrolünü uygular.

**8. `sp_checkin` ve `sp_checkout` çağrılarında neden `@Transactional(propagation = Propagation.NOT_SUPPORTED)` kullandınız?**
- Bu iki saklı yordam kendi `START TRANSACTION / COMMIT / ROLLBACK` bloklarını MySQL içinde yönetir. Spring dışarıda bir transaction açsaydı MySQL, prosedür içindeki `START TRANSACTION` komutunu gördüğü anda dış transaction'ı örtük olarak `COMMIT` eder ve atomikliği bozardı. `NOT_SUPPORTED` ile Spring transaction'ını devre dışı bırakıp kontrolü tamamen saklı yordama teslim ediyoruz.

**9. Rezervasyon onaylandığında e-posta nasıl gönderiliyor? Mailpit kapalıysa onay işlemi geri alınır mı?**
- `RezervasyonService.approve` (`@Transactional`) durumu `ONAYLI` yaptıktan sonra `RezervasyonOnaylandiEvent` yayımlar. `RezervasyonMailListener`, `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async` ile yalnızca DB commit'inden **sonra** ayrı bir iş parçacığında `MailService`'i tetikler. `MailService` SMTP hatalarını `try/catch` ile yakalayıp yalnızca `event=MAIL_FAILED` loglar; dolayısıyla Mailpit kapalı olsa bile rezervasyon veritabanında `ONAYLI` kalır ve HTTP yanıtı yavaşlamaz.

**10. Veritabanından fırlatılan `50001`, `50042` veya `1451` gibi MySQL hata kodları REST API'ye nasıl çevriliyor?**
- Controller ve servislerde dağınık `try/catch` yoktur. Tüm istisnalar `@RestControllerAdvice` (`GlobalExceptionHandler`) üzerinden `SqlErrorTranslator`'a düşer. Çevirmen `SQLException` kök nedenindeki sayısal `MYSQL_ERRNO` değerini okur (`50001` → `409 ERR_CAKISMA`, `50042` → `409 ERR_ODEME_TUTARI`, `1451` → `409 ERR_KAYIT_KULLANIMDA`, `1062` → `409 ERR_TEKRAR_KAYIT`) ve tek tip `ApiError` JSON gövdesi döner.

**11. Canlı bir hatada isteğin izini loglardan uçtan uca nasıl sürüyorsunuz?**
- `RequestIdFilter` her HTTP isteğinde `X-Request-Id` başlığını (yoksa 8 haneli UUID) SLF4J MDC'ye `traceId` olarak yazar ve yanıt başlığına ekler; `JwtAuthFilter` aynı MDC'ye `user` ve `rol` ekler. Asenkron e-posta iş parçacığında bile `AsyncConfig` içindeki `TaskDecorator` bu MDC haritasını kopyaladığı için HTTP, transaction, DB hatası ve mail logları tek `traceId` altında birleşir.

### Frontend & Güvenlik (12–15)

**12. Frontend'de `ProtectedRoute` ile rol koruması yapmak güvenlik için yeterli mi?**
- Hayır; `ProtectedRoute` ve rol bazlı menü yalnızca kullanıcı deneyimi (UX) içindir, tarayıcıda aşılabilir. Gerçek güvenlik backend'de `SecurityConfig` (`authenticated()`), `JwtAuthFilter` (HS256 imza doğrulaması) ve her controller metodundaki `@PreAuthorize` anotasyonlarıyla zorunlu kılınır; yetkisiz rol doğrudan API'ye istek atsa bile `403 ERR_YETKISIZ` alır.

**13. Bir misafir Postman veya tarayıcıyla başka bir misafirin rezervasyon ID'sini göndererek o kaydı görebilir veya iptal edebilir mi (IDOR)?**
- Edemez. İstemciden asla `misafirId` veya `personelId` alınmaz; kimlik yalnızca imzalı JWT içindeki `AppPrincipal` claim'inden okunur. Tekil rezervasyon görüntüleme (`C3`) ve iptal (`B6`) işlemlerinde `RezervasyonService`, kaydın `misafirId` alanı ile `principal.misafirId()` eşitliğini doğrular; uyuşmazsa `403 ERR_YETKISIZ` fırlatır.

**14. Fiyat teklifi ve check-out borcu neden frontend'de hesaplanmıyor? Kullanıcı ek hizmet fiyatını değiştirip gönderebilir mi?**
- Fiyatlar iş mantığının tek doğruluk kaynağı olan veritabanında (`fn_oda_ucreti` ve `sp_konaklama_tutar`) hesaplanır; frontend yalnızca sunucudan gelen tutarları gösterir. Ek hizmet eklerken (`C7`) istemci yalnızca `ekHizmetId` ve `adet` gönderir; birim fiyat sunucuda `ek_hizmet` tablosundan okunup `konaklama_hizmeti.birim_fiyat` alanına kopyalanır. Check-out'ta (`C9`) ise gönderilen ödeme tutarı `sp_checkout` içinde kalan borçla birebir karşılaştırılır.

**15. Kullanıcının JWT süresi dolduğunda frontend nasıl davranır? `/login` ekranında yanlış şifre girildiğinde sayfa neden sonsuz yenilenmeye girmez?**
- `frontend/src/api/client.ts` içindeki response interceptor `401` aldığında `localStorage`'daki token ve kullanıcı bilgisini siler, `otel:unauthorized` olayını tetikler ve kullanıcıyı `/login`'e yönlendirir. Ancak bu akış `requestUrl.includes('/api/auth/login')` kontrolüyle login isteğini hariç tutar ve zaten `/login` veya `/register` rotasındaysa yeniden yönlendirme yapmaz; böylece yanlış şifre denemelerinde sonsuz döngü oluşmaz ve hata mesajı doğrudan `ErrorBox` içinde görünür.
