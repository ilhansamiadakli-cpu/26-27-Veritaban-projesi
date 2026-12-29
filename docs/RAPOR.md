# Otel Rezervasyon ve Konaklama Yönetim Sistemi — Proje Teslim Raporu

**Ders:** Veritabanı Yönetim Sistemleri (2026–2027)  
**Proje Ekibi:** İlhan Sami Adaklı (455116) · Yusuf Sercan İşçi (455142)  
**Veritabanı & Uygulama Yığını:** MySQL 8.4 (`InnoDB`, `utf8mb4_0900_ai_ci`, `+03:00`) · Java 21 / Spring Boot 3.5.16 (JDBC, JWT HS256, Springdoc OpenAPI, Mailpit) · React 18 / Vite 6 / TypeScript 5 / Tailwind CSS 3 / Recharts 2  
**Depo:** `https://github.com/ilhansamiadakli-cpu/26-27-Veritaban-projesi`  
**Tanıtım Videosu (YouTube):** https://youtu.be/qU2_bL-3Xxk

---

## 1. Proje Özeti ve Kapsam

**Otel Rezervasyon ve Konaklama Yönetim Sistemi**, tek bir otel işletmesinin oda, oda tipi, sezon fiyatı, misafir, rezervasyon, check-in/check-out, ek hizmet, ödeme, oda temizliği, personel ve denetim logu süreçlerini uçtan uca yöneten tam yığın (full-stack) bir uygulamadır.

Sistemin temel mimari ilkesi, kritik veri bütünlüğü ve iş kurallarının (çakışan rezervasyon engeli, sezon bazlı gece gece ücret hesabı, check-in/check-out oda durum geçişleri, atomik ödeme-kapanış `ROLLBACK` mekanizması ve JSON denetim logları) **yalnızca uygulama kodunda değil doğrudan MySQL veritabanı katmanında** zorunlu kılınmasıdır.

### 1.1. Teknoloji Yığını

| Katman | Kullanılan Teknolojiler |
|---|---|
| **Veritabanı** | MySQL 8.4 (8.0+ uyumlu), `InnoDB`, `utf8mb4_0900_ai_ci`, `+03:00` |
| **Backend** | Java 21 (Temurin LTS), Spring Boot 3.5.16, Maven Wrapper (`./mvnw`), Spring JDBC (`JdbcTemplate`, `SimpleJdbcCall`), Spring Security (Stateless JWT HS256), Spring Validation, Spring Mail, Springdoc OpenAPI (`/swagger-ui.html`) |
| **Frontend** | React 18, Vite 6, TypeScript 5, Tailwind CSS 3, TanStack Query 5, Axios, React Router 6, Recharts 2, React Hot Toast |
| **E-posta & Test** | Mailpit (SMTP `1025`, Web UI `http://localhost:8025`), JUnit 5 / MockMvc (62 test), Postman v2.1 (50 istek + `pm.test`), SQL doğrulama betikleri |

### 1.2. Ders Şartnamesi Karşılama Özeti

| Şartname Gereksinimi | Hedef | Projede Gerçekleşen |
|---|---|---|
| Normalleştirilmiş tablolar (3NF) | En az 13 tablo | **13 tablo** (`01_schema.sql`), 1NF→2NF→3NF & FD kanıtlı |
| ER Diyagramları | Raporda yer almalı | **Chen ER** (`otel_chen-er-diyagrami.png`) + **EER** (`er-diyagrami.png`) + `.mwb` |
| Örnek Veri | ≥ 20 oda, ≥ 50 misafir, ≥ 200 rez. | **20 oda, 50 misafir, 200 rezervasyon**, 138 konaklama, 128 ödeme |
| Tetikleyici (Trigger) | En az 3 | **14 trigger** (`03_triggers.sql`) |
| Saklı Yordam (Stored Procedure) | En az 3 | **6 SP + 1 fonksiyon** (`02_functions_procedures.sql`) |
| Görünüm (View) | En az 2 | **4 view** (`04_views.sql`) |
| Transaction (`ROLLBACK`) | En az 1 (Check-out) | `sp_checkout` atomik `START TRANSACTION` / `ROLLBACK` / `RESIGNAL` |
| İndeks Performans Karşılaştırması | Tarih, `oda_no`, `misafir.eposta` | **Q1–Q6** gerçek `EXPLAIN ANALYZE` indeksli vs `IGNORE INDEX` kanıtları |
| REST API + Katmanlı Mimari + JWT | 3 rol, SP/View çağrısı | 31+ uç nokta (`A1–A3`, `B1–B7`, `C1–C13`, `D1–D8`), `@PreAuthorize` + IDOR koruması |
| Frontend Ekranları | Misafir, Resepsiyon, Yönetici | 3 rol için **14 aktif ekran** + rol korumalı yönlendirme |
| Ek Puan Özellikleri | E-posta, grafikler | **Mailpit asenkron onay e-postası** + **Recharts doluluk/gelir grafikleri** |

---

## 2. Veritabanı Tasarımı, ER Diyagramları ve 3NF Analizi

### 2.1. Kavramsal Varlık-İlişki Modeli (Chen ER)

Sistemdeki 13 varlık, nitelikler, birincil anahtarlar ve kardinalite ilişkileri Chen notasyonu ile modellenmiştir:

![Kavramsal Chen ER Diyagramı](./otel_chen-er-diyagrami.png)

### 2.2. İlişkisel Veritabanı Modeli (EER — MySQL Workbench)

Mevcut şemadan MySQL Workbench *Reverse Engineer* ile üretilen fiziksel EER diyagramı (düzenlenebilir model: `docs/otel-veritabani-modeli.mwb`):

![İlişkisel EER Diyagramı](./er-diyagrami.png)

### 2.3. 1NF → 2NF → 3NF Geçişi ve Fonksiyonel Bağımlılık (FD) Analizi (13 Tablo)

Tüm tablolarda tek sütunlu yapay birincil anahtar (`id`) kullanılır; bu sayede bileşik anahtar kaynaklı kısmi bağımlılık (2NF ihlali) engellenmiştir. Tüm alanlar atomiktir (1NF) ve anahtar dışı sütunlar arasında geçişli bağımlılık bulunmaz (3NF).

| # | Tablo | PK / Aday Anahtar(lar) | Temel Fonksiyonel Bağımlılıklar (FD) | 1NF → 2NF → 3NF Doğrulaması |
|---|---|---|---|---|
| 1 | `oda_tipi` | PK: `id` · CK: `tip_adi` | `id → {tip_adi, kapasite, aciklama, temel_fiyat}`; `tip_adi → tüm alanlar` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Oda nitelikleri `oda`'dan ayrı tutularak geçişlilik önlendi. |
| 2 | `oda` | PK: `id` · CK: `oda_no` | `id → {oda_no, kat, oda_tipi_id, durum}`; `oda_no → tüm alanlar` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** `tip_adi`/`kapasite`/`temel_fiyat` burada tutulmaz. |
| 3 | `sezon_fiyati` | PK: `id` | `id → {oda_tipi_id, sezon_adi, baslangic_tarihi, bitis_tarihi, gecelik_fiyat}` | **1NF:** Her dönem tek satır. **2NF:** Tek PK. **3NF:** Oda tipi tekrarlanmaz; çakışma trigger ile engellenir. |
| 4 | `misafir` | PK: `id` · CK: `(kimlik_turu, kimlik_no)`, `eposta` | `id → tüm alanlar`; `(kimlik_turu, kimlik_no) → tüm alanlar`; `eposta → tüm alanlar` | **1NF:** Atomik kimlik/iletişim. **2NF:** Bileşik CK'ya kısmi bağımlılık yok. **3NF:** Türetilmiş `yas` saklanmaz. |
| 5 | `personel` | PK: `id` | `id → {ad, soyad, gorev, ise_giris_tarihi}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Giriş hesabı `kullanici` tablosuna ayrılarak gereksiz NULL önlendi. |
| 6 | `kullanici` | PK: `id` · CK: `kullanici_adi`, `misafir_id`, `personel_id` | `id → {kullanici_adi, sifre_hash, rol, misafir_id, personel_id, olusturma_zamani}`; `kullanici_adi → tüm alanlar` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Misafir/personel nitelikleri kopyalanmaz; ayrık bağ `ck_kullanici_baglanti` ile zorunludur. |
| 7 | `rezervasyon` | PK: `id` | `id → {misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum, olusturma_zamani}` | **1NF:** Tekrarlayan grup yok. **2NF:** Tek PK. **3NF:** Türetilmiş `gece_sayisi`/`toplam_tutar` saklanmaz (`fn_oda_ucreti`). |
| 8 | `konaklama` | PK: `id` · CK: `rezervasyon_id` | `id → {rezervasyon_id, giris_zamani, cikis_zamani, giris_personel_id, cikis_personel_id}`; `rezervasyon_id → tüm alanlar` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Türetilmiş `durum` tutulmaz (`cikis_zamani IS NULL`). |
| 9 | `ek_hizmet` | PK: `id` · CK: `hizmet_adi` | `id → {hizmet_adi, birim_fiyat}`; `hizmet_adi → {id, birim_fiyat}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Tüm alanlar yalnızca aday anahtara bağlı. |
| 10 | `konaklama_hizmeti` | PK: `id` | `id → {konaklama_id, ek_hizmet_id, adet, birim_fiyat, tarih}` | **1NF:** Her hizmet satırı atomik. **2NF:** Tek PK. **3NF:** `birim_fiyat` satış anındaki tarihsel fiyattır (`ek_hizmet.birim_fiyat`'a geçişli bağlı değil); `satir_toplami` saklanmaz. |
| 11 | `odeme` | PK: `id` | `id → {konaklama_id, tutar, odeme_turu, odeme_zamani}` | **1NF:** Atomik. **2NF:** Tek PK. **3NF:** Misafir/rezervasyon bilgisi `konaklama` üzerinden gelir. |
| 12 | `temizlik_kaydi` | PK: `id` | `id → {oda_id, personel_id, tarih, durum}` | **1NF:** Atomik olay satırı. **2NF:** Tek PK. **3NF:** Oda/personel nitelikleri tekrarlanmaz. |
| 13 | `islem_log` | PK: `id` | `id → {tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici, uygulama_kullanici, uygulama_rol, islem_zamani}` | **1NF:** Her denetim kaydı tek satır (`eski_deger`/`yeni_deger` değişmez JSON anlık görüntüsü). **2NF:** Tek PK. **3NF:** Olay anı bağlamı doğrudan `id`'ye bağlı. |

### 2.4. Kritik Kısıtlar ve Başlangıç (Seed) Verisi

- **Veri Bütünlüğü Kısıtları:** Tüm 14 yabancı anahtarda `ON DELETE RESTRICT` uygulanır (kullanımdaki kayıt silinirse MySQL `1451` → API `409 ERR_KAYIT_KULLANIMDA`). `ck_kullanici_baglanti` kısıtı misafir hesabında yalnızca `misafir_id`, personel hesabında yalnızca `personel_id` dolu olmasını zorunlu kılar. `ck_rezervasyon_tarih` ve `ck_rezervasyon_sure` 1–30 gece sınırını; `ck_misafir_tc` 0 ile başlamayan 11 haneli TC biçimini; `uq_konaklama_rezervasyon` tek rezervasyona tek check-in kuralını garanti eder.
- **Deterministik Seed Verisi (`database/05_seed.sql`):** Trigger'lar açıkken yüklenerek kendi çakışmasızlık testinden geçer: **3** `oda_tipi`, **20** `oda` (101–405), **18** `sezon_fiyati`, **5** `ek_hizmet`, **6** `personel`, **50** `misafir`, **8** `kullanici`, **200** `rezervasyon`, **138** `konaklama`, **144** `konaklama_hizmeti`, **128** `odeme`, **129** `temizlik_kaydi`.

---

## 3. Veritabanı Nesneleri: Fonksiyon, Prosedür, Trigger, View ve Transaction

### 3.1. Fonksiyon ve 6 Saklı Yordam (`database/02_functions_procedures.sql`)

| Nesne | Görevi ve Kilit Özellikleri |
|---|---|
| `fn_oda_ucreti(tip_id, giris, cikis)` | `WITH RECURSIVE` CTE ile `[giris, cikis)` aralığındaki her geceyi üretir; o geceye denk gelen `sezon_fiyati` varsa onu, yoksa `oda_tipi.temel_fiyat` değerini toplayarak iki sezona yayılan rezervasyonları hatasız hesaplar. |
| `sp_rezervasyon_kontrol` | Rezervasyon `BEFORE INSERT/UPDATE` tetikleyicilerinden çağrılır. Önce `oda` satırını `SELECT ... FOR UPDATE` ile kilitleyerek eşzamanlı rezervasyon yarış koşulunu önler; ardından kapasite (`50003`), bakım (`50005`) ve `FOR SHARE` kilitli okumayla tarih çakışmasını (`50001`) denetler. |
| `sp_bos_odalar` | Verilen tarih aralığı (≤ 30 gece), opsiyonel oda tipi ve kişi sayısına göre `BAKIMDA` olmayan ve aktif rezervasyonla çakışmayan odaları `fn_oda_ucreti` toplam tutarıyla sıralı döner. |
| `sp_konaklama_tutar` | Yalnızca `OUT` parametrelerle (`p_oda_tutari`, `p_hizmet_tutari`, `p_toplam`, `p_odenen`) hesap döner; result set üretmediği için `sp_checkout` içinden güvenle çağrılır. |
| `sp_aylik_rapor(yil)` | `WITH RECURSIVE` ile 12 ay üretir; ay sınırını aşan konaklamaları `GREATEST`/`LEAST` ile gün bazında doğru aya böler ve kapasite, dolu gece, doluluk oranı (%) ile nakit esası ödeme toplamını döner. |
| `sp_checkin` | `START TRANSACTION` içinde rezervasyonu `FOR UPDATE` ile kilitler; `ONAYLI` (`50031`), tarih aralığında (`50032`), ilk check-in (`50033`) ve oda `BOS` (`50034`) kontrollerini geçince `konaklama` açar ve `COMMIT` eder. |
| `sp_checkout` | Konaklama kapanışı, ödeme kaydı, borç eşitliği doğrulaması ve rezervasyonun `TAMAMLANDI` yapılmasını tek atomik transaction içinde yürütür. |

### 3.2. `sp_checkout` Atomik `START TRANSACTION` / `ROLLBACK` / `RESIGNAL` Akışı

Prosedür başında `DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;` tanımlıdır:
1. `konaklama` satırı `FOR UPDATE` ile kilitlenir (`50040` bulunamadı / `50041` zaten check-out).
2. `konaklama.cikis_zamani` ve `cikis_personel_id` güncellenir → `trg_konaklama_au` odayı `TEMIZLIKTE` yapar.
3. `odeme` satırı eklenir → `trg_odeme_ai` `islem_log` kaydı yazar.
4. `CALL sp_konaklama_tutar(...)` çağrılır; `v_odenen <> v_toplam` ise `50042 ERR_ODEME_TUTARI` fırlatılır → **`EXIT HANDLER` tüm işlemi (`konaklama`, `oda`, `odeme` ve `islem_log`) tek seferde `ROLLBACK` eder.**
5. Tutar tam eşitse `rezervasyon.durum = 'TAMAMLANDI'` yapılır ve `COMMIT` edilir.

### 3.3. 14 Tetikleyici (`database/03_triggers.sql`) ve 4 Görünüm (`database/04_views.sql`)

| Kategori | Nesneler | Görev Özeti |
|---|---|---|
| **Rezervasyon İş Kuralları (2)** | `trg_rezervasyon_bi`, `trg_rezervasyon_bu` | `sp_rezervasyon_kontrol` çağrısı ile çakışma/kapasite/bakım kontrolü; `IPTAL` rezervasyonun yeniden açılmasını engelleme (`50008`). |
| **Oda Durum Otomasyonu (3)** | `trg_konaklama_ai`, `trg_konaklama_au`, `trg_temizlik_ai` | Check-in → `DOLU`; check-out → `TEMIZLIKTE`; temizlik `TAMAMLANDI` → `BOS`, `BAKIM_GEREKLI` → `BAKIMDA` (`DOLU` odaya dokunmaz). |
| **Denetim Logları (6)** | `trg_rezervasyon_{ai,au,ad}`, `trg_odeme_{ai,au,ad}` | `rezervasyon` ve `odeme` tablolarındaki her `INSERT`/`UPDATE`/`DELETE` işlemini `JSON_OBJECT` eski/yeni anlık görüntüsü ve `USER()` bilgisiyle `islem_log` tablosuna yazar. |
| **Sezon & Ek Hizmet Koruması (3)** | `trg_sezon_fiyati_{bi,bu}`, `trg_konaklama_hizmeti_bi` | Aynı oda tipinde sezon çakışmasını (`50010`) ve kapanmış konaklamaya ek hizmet eklenmesini (`50020`) engeller. |
| **Görünümler (4)** | `v_bugun_giris_cikis`, `v_oda_durum`, `v_rezervasyon_detay`, `v_misafir_gecmis` | Resepsiyon bugün panosu, 20 odalık durum + son temizlik panosu, rezervasyon detay listeleri ve misafir geçmiş konaklamaları. |

> **Özel Hata Katalogu (`SIGNAL SQLSTATE '45000'`):** `50001`–`50008` (rezervasyon/tarih/kapasite/bakım), `50010` (sezon çakışma), `50020` (konaklama kapalı), `50030`–`50034` (check-in kuralları), `50040`–`50042` (check-out ve ödeme tutarı).

---

## 4. İndeksleme ve Performans Karşılaştırması (`EXPLAIN ANALYZE`)

**Ölçüm Ortamı:** MySQL `8.4.11` (`InnoDB`). Mevcut şema değiştirilmeden her sorgu önce varsayılan B-Tree indeksiyle, ardından `IGNORE INDEX (...)` ile tam tablo taraması (`Table scan`) zorlanarak ölçülmüştür. Q1–Q4 `otel_db_test` (`rezervasyon` = 206, `sezon_fiyati` = 18, `islem_log` = 18), şartnamede zorunlu tutulan Q5 (`oda.oda_no`) ve Q6 (`misafir.eposta`) ise yerel `otel_db` (`oda` = 20, `misafir` = 50) üzerinde salt-okunur ölçülmüştür.

### 4.1. Özet Karşılaştırma Tablosu

| Sorgu | Hedef İndeks | İndeksli Plan | İndekssiz Plan | Maliyet (İndeksli → İndekssiz) | İncelenen Satır | Süre ms (İndeksli → İndekssiz) | Hızlanma |
|---|---|---|---|---|---|---|---|
| **Q1** Oda müsaitlik / çakışma (`rezervasyon`) | `idx_rez_oda_tarih` (`oda_id, giris_tarihi, cikis_tarihi`) | `Index range scan` + ICP | `Table scan` | `3.86` → `20.00` (**5.2×**) | `1` → `206` | `0.0197` → `0.0700` | **3.6×** |
| **Q2** Sezon fiyatı (`sezon_fiyati`) | `idx_sezon_tip_tarih` (`oda_tipi_id, baslangic, bitis`) | `Index range scan (reverse)` (Sort yok) | `Table scan` + `Sort` | `1.61` → `2.05` (**1.3×**) | `1` → `18` | `0.0105` → `0.0198` | **1.9×** |
| **Q3** Misafir listesi (`rezervasyon`) | `fk_rezervasyon_misafir` (`misafir_id`) | `Index lookup` | `Table scan` | `0.93` → `20.90` (**22.5×**) | `9` → `206` | `0.0212` → `0.0845` | **4.0×** |
| **Q4a** Log tablo+kayıt (`islem_log`) | `idx_log_tablo_kayit` (`tablo_adi, kayit_id`) | `Index lookup` | `Table scan` | `0.35` → `2.05` (**5.9×**) | `1` → `18` | `0.0077` → `0.0134` | **1.7×** |
| **Q4b** Log zaman sırası (`islem_log`) | `idx_log_zaman` (`islem_zamani`) | `Index range scan (reverse)` (Sort yok) | `Table scan` + `Sort` | `0.71` → `0.85` (**1.2×**) | `0` → `18` | `0.0044` → `0.0120` | **2.7×** |
| **Q5** Oda numarası (`oda.oda_no`) | `uq_oda_oda_no` (`oda_no`, UNIQUE B-Tree) | `const` (`Rows fetched before execution`) | `Table scan` | `0.00` → `2.25` | `1` → `20` | `0.000125` → `0.0317` | **253.6×** |
| **Q6** Misafir e-posta (`misafir.eposta`) | `uq_misafir_eposta` (`eposta`, UNIQUE B-Tree) | `const` (`Rows fetched before execution`) | `Table scan` | `0.00` → `5.25` | `1` → `50` | `0.000084` → `0.0558` | **664.3×** |

### 4.2. Kritik `EXPLAIN ANALYZE` Çıktılarından Örnekler

**Q1 — Çakışma Kontrolü (`idx_rez_oda_tarih` vs `IGNORE INDEX`):**
```text
[İndeksli]  -> Filter: (r.durum <> 'IPTAL')  (cost=3.86 rows=2.17) (actual time=0.0189..0.0197 rows=1 loops=1)
                -> Index range scan on r using idx_rez_oda_tarih over (oda_id = 1 AND giris_tarihi < '2026-12-10'), with index condition: ... (rows=1)
[İndekssiz] -> Filter: (...)  (cost=20 rows=1.03) (actual time=0.0197..0.07 rows=1 loops=1)
                -> Table scan on r  (cost=20 rows=206) (actual time=0.0152..0.0577 rows=206 loops=1)
```

**Q5 — Oda Numarası Arama (`oda.oda_no = '203'`, `uq_oda_oda_no`):**
```text
[EXPLAIN]   type=const | key=uq_oda_oda_no | key_len=42 | ref=const | rows=1 | filtered=100.00
[İndeksli]  -> Rows fetched before execution  (cost=0..0 rows=1) (actual time=84e-6..125e-6 rows=1 loops=1)
[İndekssiz] -> Filter: (o.oda_no = '203')  (cost=2.25 rows=1) (actual time=0.0272..0.0317 rows=1 loops=1)
                -> Table scan on o  (cost=2.25 rows=20) (actual time=0.022..0.0273 rows=20 loops=1)
```

**Q6 — Misafir E-posta Arama (`misafir.eposta = 'misafir25@ornek.com'`, `uq_misafir_eposta`):**
```text
[EXPLAIN]   type=const | key=uq_misafir_eposta | key_len=482 | ref=const | rows=1 | filtered=100.00
[İndeksli]  -> Rows fetched before execution  (cost=0..0 rows=1) (actual time=42e-6..84e-6 rows=1 loops=1)
[İndekssiz] -> Filter: (m.eposta = 'misafir25@ornek.com')  (cost=5.25 rows=1) (actual time=0.0365..0.0558 rows=1 loops=1)
                -> Table scan on m  (cost=5.25 rows=50) (actual time=0.0168..0.0448 rows=50 loops=1)
```

> **Ölçeklenebilirlik Değerlendirmesi:** Örnek veri boyutlarında dahi indeksler taranan satır sayısını 20–206 satırdan 1–9 satıra indirir ve `Q2`/`Q4b`'de `Sort` aşamasını tamamen kaldırır. Veri hacmi yüz binlerce kayda çıktığında B-Tree indeksler `O(log n)` erişim maliyetini korurken indekssiz sorgular `O(n)` doğrusal yavaşlar. Tüm ham çıktılar `docs/PERFORMANS.md` içindedir.

---

## 5. Backend Mimarisi, Güvenlik Sertleştirmesi ve Ek Puan Modülleri

### 5.1. Katmanlı Mimari ve Saf JDBC Seçimi

Backend kesin sorumluluk sınırlarına sahip katmanlardan oluşur:
- **Controller (`controller/`, `controller/admin/`):** HTTP isteklerini karşılar, `@Valid` ve `@PreAuthorize` uygular, tek bir servis metodunu çağırır.
- **Service (`service/`, `service/admin/`):** Uygulama iş kurallarını (≥ 18 yaş, geçmişe rezervasyon yasağı, iptal sahiplik/tarih kuralları), transaction sınırlarını ve olay yayımlamayı yönetir.
- **Repository / DAO (`dao/`, 12 `@Repository` sınıfı):** `JdbcTemplate` ve `SimpleJdbcCall` ile tüm CRUD, `v_*` görünüm okumaları, `fn_oda_ucreti` ve `sp_*` çağrılarını `?` parametreli `PreparedStatement` ile (SQL Injection'a kapalı) yürütür. Trigger/SP katmanıyla önbellek çelişkisini önlemek için JPA dirty-checking yerine saf JDBC ve değişmez Java `record` DTO'ları (`dto/request`, `dto/response`) ile `entity/enums` kullanılmıştır.

### 5.2. Güvenlik, JWT, IDOR Engeli ve Güvenlik Sertleştirmesi

- **Stateless HS256 JWT:** `SecurityConfig` → `JwtAuthFilter` → `JwtService` akışı ile her korumalı istek `Authorization: Bearer <token>` üzerinden doğrulanır; parolalar `BCryptPasswordEncoder(10)` ile saklanır.
- **3 Rol & IDOR Koruması:** `MISAFIR`, `RESEPSIYON` ve `YONETICI` rolleri her uç noktada `@PreAuthorize` ile zorunlu kılınır. İstemciden asla `misafirId` veya `personelId` alınmaz; kimlik doğrudan imzalı JWT'deki `AppPrincipal` claim'inden okunur ve başkasının kaydına erişim denemesinde `403 ERR_YETKISIZ` döner.
- **Merkezi Hata Yönetimi & İzlenebilirlik:** `GlobalExceptionHandler` + `SqlErrorTranslator`, MySQL `50001`–`50042` ile `1062`/`1451`/`1452`/`3819` kodlarını sayısal `MYSQL_ERRNO` üzerinden standart Türkçe `ApiError` JSON yanıtına çevirir. `RequestIdFilter` her isteğe `traceId` atar.
- **Transaction Sınırı (`NOT_SUPPORTED`):** `sp_checkin` ve `sp_checkout` kendi `START TRANSACTION / COMMIT / ROLLBACK` bloklarını yönettiği için `KonaklamaService` bu metotlarda `@Transactional(propagation = Propagation.NOT_SUPPORTED)` kullanarak MySQL'de örtük commit riskini ortadan kaldırır.
- **Güvenlik Sertleştirmesi (10–11.12.2026):** `backend/src/main/resources/application.yml` içindeki sabit veritabanı kimlik bilgileri ve varsayılan JWT anahtarı (CWE-798) kaldırılarak `DB_USERNAME`, `DB_PASSWORD` ve `JWT_SECRET` ortam değişkenleri zorunlu kılınmış, `root` yerine sınırlı `otel_app` hesabı kullanılmış ve Windows/macOS uyumluluğu için `connectionTimeZone=Europe/Istanbul` sabitlenmiştir (`docs/raporlar/01-veritabani-ve-jwt-guvenligi.md`).

### 5.3. Ek Puan 1 — Asenkron E-posta Bildirimi (`Mailpit`)

Resepsiyon bir rezervasyonu onayladığında (`PUT /api/rezervasyonlar/{id}/onayla`), `RezervasyonService.approve` veritabanını `ONAYLI` yaptıktan sonra `RezervasyonOnaylandiEvent` yayımlar. `RezervasyonMailListener`, `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async` ile yalnızca DB commit'inden **sonra** ayrı bir iş parçacığında `MailService.onayMailiGonder` metodunu tetikler (`AsyncConfig` `TaskDecorator` ile `traceId` MDC'sini kopyalar). Türkçe HTML onay e-postası yerel **Mailpit** (`localhost:1025`, Web UI `http://localhost:8025`) üzerinden gönderilir; SMTP kapalı olsa bile hata `try/catch` ile izole edilerek `MAIL_FAILED` loglanır ve onay işlemi asla geri alınmaz.

---

## 6. Frontend Mimarisi ve Ek Puan Grafik Ekranı

Frontend (`frontend/src/`), **React 18 + Vite 6 + TypeScript 5 + Tailwind CSS 3 + TanStack Query 5 + Recharts 2** ile geliştirilmiştir:

- **API İstemcisi (`api/client.ts`):** Request interceptor her isteğe `Authorization: Bearer <token>` ekler; response interceptor backend'in `ApiError` yapısını `ErrorBox` bileşeninde Türkçe alan/iş kuralı hatası olarak gösterir ve login dışı `401` yanıtlarında oturumu temizleyip `/login`'e yönlendirir.
- **Rol Korumalı Ekran Akışları (`ProtectedRoute` + `AppLayout`):**
  - **Misafir (`/misafir/*`):** `OdaAraPage` (tarih/oda tipi/kişi filtresi + `fn_oda_ucreti` fiyat önizleme + rezervasyon), `RezervasyonlarimPage` (listeleme + iptal), `GecmisPage` (tamamlanan konaklamalar).
  - **Resepsiyon (`/resepsiyon/*`):** `BugunPage` (`v_bugun_giris_cikis` + hızlı check-in/out), `RezervasyonlarPage` (filtre, onaylama/Mailpit, iptal), `KonaklamaPage` (hesap özeti, ek hizmet ekleme, atomik check-out), `OdaDurumPage` (`v_oda_durum` + kat görevlisiyle temizlik kaydı).
  - **Yönetici (`/yonetici/*` + Resepsiyon erişimi):** `RaporlarPage`, `OdalarPage`, `OdaTipleriPage`, `SezonFiyatlariPage`, `EkHizmetlerPage`, `PersonelPage`, `IslemLogPage` (`eskiDeger → yeniDeger` JSON fark görünümü).
- **Ek Puan 2 — Recharts Grafikleri (`RaporlarPage.tsx`):** `GET /api/admin/raporlar/aylik?yil=YYYY` (`sp_aylik_rapor`) verisini yıllık özet kartları, **Aylık Doluluk Oranı (`BarChart`, `%`)**, **Aylık Gelir (`LineChart`, `₺`)** ve 12 satırlık detay tablosu olarak görselleştirir.

---

## 7. Test Senaryoları, Doğrulama Sonuçları ve Postman / Swagger

### 7.1. Veritabanı Toplu Doğrulama Sonuçları (`otel_db`, 15/15 PASS)

Yerel MySQL `otel_db` üzerinde çalıştırılan salt-okunur toplu kontrol ve saklı yordam doğrulama sonuçları (`docs/raporlar/02-veritabani-test-raporu.md`):

| Kontrol Alanı | Doğrulanan Sonuç | Durum |
|---|---|---|
| Tablo / PK / FK / Trigger / SP / View envanteri | 13 tablo, 13 PK, 14 FK, 14 trigger, 6 SP, 4 view | **PASS** |
| Örnek veri alt sınırları | 20 oda (≥20), 50 misafir (≥50), 200+ rezervasyon (≥200) | **PASS** |
| `CALL sp_bos_odalar('2026-12-12','2026-12-13',NULL,1)` | 15 müsait oda; Standart 1.500₺, Deluxe 2.500₺, Suit 4.000₺; dolu oda 101 hariç | **PASS** |
| `CALL sp_konaklama_tutar(2, ...)` | Oda: 6.000 TL, Ek Hizmet: 1.400 TL, Toplam: 7.400 TL, Ödenen: 7.400 TL (bağımsız SQL ile birebir) | **PASS** |
| `CALL sp_aylik_rapor(2026)` | 12 ay eksiksiz; yıllık toplam 7.300 oda-gece kapasite, **492 dolu gece**, **128 ödeme**, **1.029.200 TL** gelir | **PASS** |
| `v_bugun_giris_cikis`, `v_oda_durum`, `v_rezervasyon_detay` | Günlük giriş/çıkışlar, 20 oda durumu ve rezervasyon sayıları tutarlı | **PASS** |

### 7.2. Otomatik SQL, Backend ve Frontend Test Paketleri

- **SQL Davranış Testleri (`database/tests/10..40`):** Şema kısıtları (`10_schema_test.sql`), çakışma/sezon/oda durumu/log tetikleyicileri (`20_trigger_test.sql`), fonksiyon/prosedür/view doğrulamaları (`30_procedure_view_test.sql`) ve `sp_checkout` eksik ödemede `50042` + tam `ROLLBACK` (`40_checkout_tx_test.sql`).
- **Backend Testleri (`./mvnw verify` — 62 Test, 0 Hata):**
  - *Birim testleri (35):* `JwtServiceTest`, `SqlErrorTranslatorTest`, `MailServiceTest`.
  - *Entegrasyon testleri (27, `otel_db_test`):* `AuthIT` (kayıt/giriş/401/403), `MisafirApiIT` (B1–B7 + IDOR 403 + çakışma 409), `ResepsiyonApiIT` (check-in → ek hizmet → eksik ödeme `50042` ROLLBACK → tam ödeme check-out → tekrar check-out `50041` → temizlik `BOS`), `YoneticiApiIT` (D1–D8 + `50010` sezon çakışma + aylık rapor + log), `MailIT` (onayda mail tetikleme + SMTP hatasında onay korunumu).
- **Frontend Kalite Kontrolü (`cd frontend && npm run check`):** TypeScript (`tsc --noEmit`), ESLint (`eslint .`) ve Vite production build **0 hata, 0 uyarı**.

### 7.3. Postman v2.1 Koleksiyonu (`docs/otel-api.postman_collection.json`) ve Swagger UI

- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (OpenAPI 3.0, tüm uç noktalar canlı test edilebilir).
- **Postman Koleksiyonu:** **4 klasör, 50 istek** (`Auth`, `Misafir`, `Resepsiyon`, `Yönetici`), `baseUrl` ve otomatik dolan `token` değişkenleri. Kritik senaryolarda otomatik `pm.test(...)` doğrulamaları yer alır:

| Senaryo (Postman İsteği) | Beklenen HTTP | Doğrulanan `pm.test(...)` Koşulu |
|---|---|---|
| `A2` Giriş Yap (Misafir / Resepsiyon / Yönetici) | `200 OK` | `token` boş değil, `kullanici.rol` beklenen role eşit, `token` değişkeni otomatik kaydedilir |
| `B2` Müsait Odaları Ara (`sp_bos_odalar`) | `200 OK` | Yanıt dizi döner; `odaId`, `odaNo`, `toplamTutar` alanları mevcut |
| `B4` Yeni Rezervasyon Oluştur | `201 Created` | `id` sayısal, `durum === 'BEKLEMEDE'`, `odaTutari > 0`, `rezervasyonId` kaydedilir |
| `B4 (Çakışma Demo)` — Çakışan Tarih | `409 Conflict` | `status === 409`, `kod === 'ERR_CAKISMA'` (MySQL `50001` trigger engeli) |
| `C5` Check-in Yap (`sp_checkin`) | `201 Created` | `konaklamaId`, `rezervasyonId`, `odaNo` döner; `konaklamaId` kaydedilir |
| `C9 (ROLLBACK Demo)` — Eksik Ödeme | `409 Conflict` | `status === 409`, `kod === 'ERR_ODEME_TUTARI'` (MySQL `50042` + tam `ROLLBACK`) |
| `C9` Doğru Check-out (`sp_checkout`) | `200 OK` | `odemeId` oluşur, `tutar > 0`, `odaDurumu === 'TEMIZLIKTE'` |

---

## 8. Yerel Kurulum, Demo Hesapları ve İlgili Belgeler

### 8.1. Hızlı Çalıştırma Adımları

1. **Veritabanını sıfırla:** `./database/reset_db.sh otel_db`
2. **Mailpit'i başlat:** `mailpit` (Web UI: `http://localhost:8025`, SMTP: `1025`)
3. **Backend'i başlat (ortam değişkenleriyle):**
   ```bash
   export DB_USERNAME=otel_app
   export DB_PASSWORD=otel_app123
   export JWT_SECRET=$(openssl rand -base64 32)
   cd backend && ./mvnw spring-boot:run
   ```
4. **Frontend'i başlat:** `cd frontend && npm install && npm run dev` (`http://localhost:5173`)

### 8.2. Demo Giriş Bilgileri (Tüm Şifreler: `Sifre123!`)

| Kullanıcı Adı | Rol | Açılış Ekranı |
|---|---|---|
| `yonetici` | `YONETICI` | `/yonetici/raporlar` (Resepsiyon ekranlarına da erişir) |
| `resepsiyon1` / `resepsiyon2` | `RESEPSIYON` | `/resepsiyon/bugun` |
| `misafir01` … `misafir05` | `MISAFIR` | `/misafir/ara` |

### 8.3. Depodaki Yardımcı Teknik Belgeler ve Tanıtım Videosu

- **YouTube Tanıtım Videosu:** https://youtu.be/qU2_bL-3Xxk
- [docs/OZET.md](./OZET.md) — Faz 1–4 detaylı mimari özeti ve 15 sözlü savunma sorusu/cevabı
- [docs/PERFORMANS.md](./PERFORMANS.md) — Q1–Q6 tüm ham `EXPLAIN` / `EXPLAIN ANALYZE` çıktıları
- [docs/otel-api.postman_collection.json](./otel-api.postman_collection.json) — 50 istekli Postman v2.1 koleksiyonu
- [docs/raporlar/01-veritabani-ve-jwt-guvenligi.md](./raporlar/01-veritabani-ve-jwt-guvenligi.md) — Güvenlik sertleştirme raporu
- [docs/raporlar/02-veritabani-test-raporu.md](./raporlar/02-veritabani-test-raporu.md) — Yerel veritabanı doğrulama raporu
