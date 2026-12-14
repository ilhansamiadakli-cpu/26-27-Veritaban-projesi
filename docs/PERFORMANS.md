# Veritabanı İndeks Performans Kanıtları (`EXPLAIN ANALYZE`)

Bu belge, **Otel Rezervasyon ve Konaklama Yönetim Sistemi** projesindeki temel B-Tree indekslerinin (şartnamede zorunlu tutulan rezervasyon tarihleri, `oda_no` ve `misafir.eposta` dahil) sorgu yürütme planına, maliyetine ve taranan satır sayısına etkisini **MySQL 8.4.11** üzerinde çalıştırılan gerçek `EXPLAIN ANALYZE` çıktılarıyla kanıtlar.

- **Ölçüm Şemaları:** Q1–Q4 `otel_db_test` üzerinde, şartname zorunlu sütunları olan Q5 (`oda.oda_no`) ve Q6 (`misafir.eposta`) yerel `otel_db` üzerinde salt-okunur ölçülmüştür (şema veya veri değiştirilmemiştir).
- **Motor & İstatistikler:** `InnoDB`; Q1–Q4 öncesinde `ANALYZE TABLE rezervasyon, sezon_fiyati, islem_log;` çalıştırılmıştır.
- **Tablo Boyutları (ölçüm anı):** `rezervasyon` = 206 satır, `sezon_fiyati` = 18 satır, `islem_log` = 18 satır (`otel_db_test`); `oda` = 20 satır, `misafir` = 50 satır (`otel_db`).
- **Karşılaştırma Yöntemi:** Mevcut şema bozulmadan her sorgu önce varsayılan indeksli planıyla, ardından geçici `IGNORE INDEX (...)` ipucuyla tam tablo taraması (`Table scan`) zorlanarak ölçülmüştür.

---

## Özet Karşılaştırma Tablosu

| Sorgu | Hedef İndeks | İndeksli Plan | İndekssiz Plan | Maliyet (İndeksli → İndekssiz) | İncelenen Satır (İndeksli → İndekssiz) | Süre ms (İndeksli → İndekssiz) | Hızlanma |
|---|---|---|---|---|---|---|---|
| **Q1** Oda müsaitlik / çakışma (`rezervasyon`) | `idx_rez_oda_tarih` (`oda_id, giris_tarihi, cikis_tarihi`) | `Index range scan` + ICP | `Table scan` | `3.86` → `20.00` (**5.2×** düşük) | `1` → `206` | `0.0197` → `0.0700` | **3.6×** |
| **Q2** Sezon fiyatı arama (`sezon_fiyati`) | `idx_sezon_tip_tarih` (`oda_tipi_id, baslangic_tarihi, bitis_tarihi`) | `Index range scan (reverse)` + ICP (Sort yok) | `Table scan` + `Sort` | `1.61` → `2.05` (**1.3×** düşük) | `1` → `18` | `0.0105` → `0.0198` | **1.9×** |
| **Q3** Misafir rezervasyon listesi (`rezervasyon`) | `fk_rezervasyon_misafir` (`misafir_id`) | `Index lookup` | `Table scan` | `0.93` → `20.90` (**22.5×** düşük) | `9` → `206` | `0.0212` → `0.0845` | **4.0×** |
| **Q4a** Denetim logu tablo+kayıt (`islem_log`) | `idx_log_tablo_kayit` (`tablo_adi, kayit_id`) | `Index lookup` | `Table scan` | `0.35` → `2.05` (**5.9×** düşük) | `1` → `18` | `0.0077` → `0.0134` | **1.7×** |
| **Q4b** Denetim logu zaman aralığı (`islem_log`) | `idx_log_zaman` (`islem_zamani`) | `Index range scan (reverse)` (Sort yok) | `Table scan` + `Sort` | `0.71` → `0.85` (**1.2×** düşük) | `0` → `18` | `0.0044` → `0.0120` | **2.7×** |
| **Q5** Oda numarası arama (`oda.oda_no`, `otel_db`) | `uq_oda_oda_no` (`oda_no`, UNIQUE B-Tree) | `const` (`Rows fetched before execution`) | `Table scan` | `0.00` → `2.25` | `1` → `20` | `0.000125` → `0.0317` | **253.6×** |
| **Q6** Misafir e-posta arama (`misafir.eposta`, `otel_db`) | `uq_misafir_eposta` (`eposta`, UNIQUE B-Tree) | `const` (`Rows fetched before execution`) | `Table scan` | `0.00` → `5.25` | `1` → `50` | `0.000084` → `0.0558` | **664.3×** |

> **Ölçeklenebilirlik Yorumu (`SPEC.md §5.12`):** `otel_db_test` üzerindeki 206 satırlık örnek veri kümesinde her iki plan da milisaniyenin altında çalışsa da **yürütme planı farkı nettir**: indeksli sorgular `O(log n)` B-Tree araması ile yalnızca 1–9 satıra dokunurken, indekssiz sorgular `O(n)` tam tablo taraması (`rows=206`) ve ek `Sort` aşaması yürütür. Veri hacmi yüz binlerce rezervasyona büyüdüğünde tam tablo taraması doğrusal olarak yavaşlarken B-Tree indeksli sorgular milisaniye altı süresini korur.

---

## 1. Q1 — Oda Müsaitlik / Çakışma Kontrolü (`rezervasyon`)

**Kullanıldığı yer:** `sp_rezervasyon_kontrol` (`trg_rezervasyon_bi` / `trg_rezervasyon_bu`) ve `sp_bos_odalar` (`NOT EXISTS` alt sorgusu).  
**İndeks:** `idx_rez_oda_tarih (oda_id, giris_tarihi, cikis_tarihi)`

### İndeksli (Varsayılan Plan)
```sql
EXPLAIN ANALYZE
SELECT r.id
  FROM rezervasyon r
 WHERE r.oda_id = 1
   AND r.durum <> 'IPTAL'
   AND CURDATE() + INTERVAL 1 DAY < r.cikis_tarihi
   AND CURDATE() + INTERVAL 3 DAY > r.giris_tarihi;
```
```text
-> Filter: (r.durum <> 'IPTAL')  (cost=3.86 rows=2.17) (actual time=0.0189..0.0197 rows=1 loops=1)
    -> Index range scan on r using idx_rez_oda_tarih over (oda_id = 1 AND giris_tarihi < '2026-12-10'), with index condition: ((r.oda_id = 1) and (<cache>((curdate() + interval 1 day)) < r.cikis_tarihi) and (<cache>((curdate() + interval 3 day)) > r.giris_tarihi))  (cost=3.86 rows=8) (actual time=0.0178..0.0185 rows=1 loops=1)
```

### İndekssiz (`IGNORE INDEX`)
```sql
EXPLAIN ANALYZE
SELECT r.id
  FROM rezervasyon r IGNORE INDEX (idx_rez_oda_tarih, idx_rez_giris, idx_rez_cikis)
 WHERE r.oda_id = 1
   AND r.durum <> 'IPTAL'
   AND CURDATE() + INTERVAL 1 DAY < r.cikis_tarihi
   AND CURDATE() + INTERVAL 3 DAY > r.giris_tarihi;
```
```text
-> Filter: ((r.oda_id = 1) and (r.durum <> 'IPTAL') and (<cache>((curdate() + interval 1 day)) < r.cikis_tarihi) and (<cache>((curdate() + interval 3 day)) > r.giris_tarihi))  (cost=20 rows=1.03) (actual time=0.0197..0.07 rows=1 loops=1)
    -> Table scan on r  (cost=20 rows=206) (actual time=0.0152..0.0577 rows=206 loops=1)
```

**Analiz:** Bileşik `idx_rez_oda_tarih` indeksi sayesinde MySQL hem `oda_id = 1` hem `giris_tarihi` aralığını indeks üzerinde daraltır ve `cikis_tarihi` koşulunu *Index Condition Pushdown (ICP)* ile tablo satırına gitmeden eler. İndeks devre dışı bırakıldığında 206 satırın tamamı okunur (`Table scan`).

---

## 2. Q2 — Sezon Fiyatı Arama (`sezon_fiyati`)

**Kullanıldığı yer:** `fn_oda_ucreti` fonksiyonu (her gece için sezon fiyatı araması).  
**İndeks:** `idx_sezon_tip_tarih (oda_tipi_id, baslangic_tarihi, bitis_tarihi)`

### İndeksli (Varsayılan Plan)
```sql
EXPLAIN ANALYZE
SELECT sf.gecelik_fiyat
  FROM sezon_fiyati sf
 WHERE sf.oda_tipi_id = 1
   AND '2026-07-15' BETWEEN sf.baslangic_tarihi AND sf.bitis_tarihi
 ORDER BY sf.baslangic_tarihi DESC
 LIMIT 1;
```
```text
-> Limit: 1 row(s)  (cost=1.61 rows=1) (actual time=0.0105..0.0105 rows=1 loops=1)
    -> Index range scan on sf using idx_sezon_tip_tarih over (oda_tipi_id = 1 AND baslangic_tarihi <= '2026-07-15') (reverse), with index condition: ((sf.oda_tipi_id = 1) and ('2026-07-15' between sf.baslangic_tarihi and sf.bitis_tarihi))  (cost=1.61 rows=3) (actual time=0.0102..0.0102 rows=1 loops=1)
```

### İndekssiz (`IGNORE INDEX`)
```sql
EXPLAIN ANALYZE
SELECT sf.gecelik_fiyat
  FROM sezon_fiyati sf IGNORE INDEX (idx_sezon_tip_tarih)
 WHERE sf.oda_tipi_id = 1
   AND '2026-07-15' BETWEEN sf.baslangic_tarihi AND sf.bitis_tarihi
 ORDER BY sf.baslangic_tarihi DESC
 LIMIT 1;
```
```text
-> Limit: 1 row(s)  (cost=2.05 rows=1) (actual time=0.0197..0.0198 rows=1 loops=1)
    -> Sort: sf.baslangic_tarihi DESC, limit input to 1 row(s) per chunk  (cost=2.05 rows=18) (actual time=0.0196..0.0196 rows=1 loops=1)
        -> Filter: ((sf.oda_tipi_id = 1) and ('2026-07-15' between sf.baslangic_tarihi and sf.bitis_tarihi))  (cost=2.05 rows=18) (actual time=0.0105..0.0138 rows=1 loops=1)
            -> Table scan on sf  (cost=2.05 rows=18) (actual time=0.00733..0.00996 rows=18 loops=1)
```

**Analiz:** İndeksli planda `idx_sezon_tip_tarih` ters yönde (`reverse`) okunarak `ORDER BY baslangic_tarihi DESC LIMIT 1` sorgusu **hiç sıralama (`Sort`) yapmadan** ilk eşleşen satırda sonlanır (`0.0105 ms`). İndekssiz planda ise tüm tablo taranır ve bellek içi sıralama yapılır (`0.0198 ms`).

---

## 3. Q3 — Misafir Rezervasyon Listesi (`rezervasyon`)

**Kullanıldığı yer:** `v_rezervasyon_detay` ve `v_misafir_gecmis` görünümleri (`GET /api/rezervasyonlar/benim`, `GET /api/konaklamalar/gecmis`).  
**İndeks:** `fk_rezervasyon_misafir (misafir_id)` (InnoDB yabancı anahtar B-Tree indeksi)

### İndeksli (Varsayılan Plan)
```sql
EXPLAIN ANALYZE
SELECT r.id, r.oda_id, r.giris_tarihi, r.cikis_tarihi, r.durum
  FROM rezervasyon r
 WHERE r.misafir_id = 1
   AND r.durum IN ('ONAYLI', 'TAMAMLANDI')
 ORDER BY r.olusturma_zamani DESC;
```
```text
-> Sort: r.olusturma_zamani DESC  (cost=0.93 rows=9) (actual time=0.021..0.0212 rows=3 loops=1)
    -> Filter: (r.durum in ('ONAYLI','TAMAMLANDI'))  (cost=0.93 rows=9) (actual time=0.0135..0.0166 rows=3 loops=1)
        -> Index lookup on r using fk_rezervasyon_misafir (misafir_id=1)  (cost=0.93 rows=9) (actual time=0.0123..0.014 rows=9 loops=1)
```

### İndekssiz (`IGNORE INDEX`)
```sql
EXPLAIN ANALYZE
SELECT r.id, r.oda_id, r.giris_tarihi, r.cikis_tarihi, r.durum
  FROM rezervasyon r IGNORE INDEX (fk_rezervasyon_misafir)
 WHERE r.misafir_id = 1
   AND r.durum IN ('ONAYLI', 'TAMAMLANDI')
 ORDER BY r.olusturma_zamani DESC;
```
```text
-> Sort: r.olusturma_zamani DESC  (cost=20.9 rows=206) (actual time=0.0842..0.0845 rows=3 loops=1)
    -> Filter: ((r.misafir_id = 1) and (r.durum in ('ONAYLI','TAMAMLANDI')))  (cost=20.9 rows=206) (actual time=0.0185..0.0802 rows=3 loops=1)
        -> Table scan on r  (cost=20.9 rows=206) (actual time=0.0172..0.0687 rows=206 loops=1)
```

**Analiz:** `fk_rezervasyon_misafir` indeksi `misafir_id = 1` için 206 satır yerine doğrudan 9 satıra erişir; tahmini maliyet `20.9`'dan `0.93`'e (**22.5×** düşüş) ve gerçek süre `0.0845 ms`'den `0.0212 ms`'ye (**4.0×** hızlanma) iner.

---

## 4. Q4 — Denetim Logları (`islem_log`)

**Kullanıldığı yer:** Yönetici denetim logları ekranı (`GET /api/admin/islem-loglari`).  
**İndeksler:** `idx_log_tablo_kayit (tablo_adi, kayit_id)` ve `idx_log_zaman (islem_zamani)`

### Q4a — Tablo ve Kayıt Bazlı Arama (`idx_log_tablo_kayit`)

**İndeksli:**
```sql
EXPLAIN ANALYZE
SELECT id, tablo_adi, islem, kayit_id, islem_zamani
  FROM islem_log
 WHERE tablo_adi = 'odeme' AND kayit_id = 130;
```
```text
-> Index lookup on islem_log using idx_log_tablo_kayit (tablo_adi='odeme', kayit_id=130)  (cost=0.35 rows=1) (actual time=0.007..0.00767 rows=1 loops=1)
```

**İndekssiz (`IGNORE INDEX`):**
```sql
EXPLAIN ANALYZE
SELECT id, tablo_adi, islem, kayit_id, islem_zamani
  FROM islem_log IGNORE INDEX (idx_log_tablo_kayit)
 WHERE tablo_adi = 'odeme' AND kayit_id = 130;
```
```text
-> Filter: ((islem_log.kayit_id = 130) and (islem_log.tablo_adi = 'odeme'))  (cost=2.05 rows=1) (actual time=0.0118..0.0134 rows=1 loops=1)
    -> Table scan on islem_log  (cost=2.05 rows=18) (actual time=0.00667..0.0117 rows=18 loops=1)
```

### Q4b — Zaman Aralığına Göre Sıralı Arama (`idx_log_zaman`)

**İndeksli:**
```sql
EXPLAIN ANALYZE
SELECT id, tablo_adi, islem, kayit_id, islem_zamani
  FROM islem_log
 WHERE islem_zamani >= NOW() - INTERVAL 1 HOUR
 ORDER BY islem_zamani DESC;
```
```text
-> Index range scan on islem_log using idx_log_zaman over ('2026-12-07 21:12:41.000' <= islem_zamani) (reverse), with index condition: (islem_log.islem_zamani >= <cache>((now() - interval 1 hour)))  (cost=0.71 rows=1) (actual time=0.00438..0.00438 rows=0 loops=1)
```

**İndekssiz (`IGNORE INDEX`):**
```sql
EXPLAIN ANALYZE
SELECT id, tablo_adi, islem, kayit_id, islem_zamani
  FROM islem_log IGNORE INDEX (idx_log_zaman)
 WHERE islem_zamani >= NOW() - INTERVAL 1 HOUR
 ORDER BY islem_zamani DESC;
```
```text
-> Sort: islem_log.islem_zamani DESC  (cost=0.85 rows=18) (actual time=0.012..0.012 rows=0 loops=1)
    -> Filter: (islem_log.islem_zamani >= <cache>((now() - interval 1 hour)))  (cost=0.85 rows=18) (actual time=0.0111..0.0111 rows=0 loops=1)
        -> Table scan on islem_log  (cost=0.85 rows=18) (actual time=0.00471..0.00946 rows=18 loops=1)
```

**Analiz:** `idx_log_tablo_kayit` noktasal `Index lookup` ile maliyeti `2.05`'ten `0.35`'e düşürürken, `idx_log_zaman` ters yönlü aralık taraması (`reverse`) ile `ORDER BY islem_zamani DESC` sıralama maliyetini tamamen ortadan kaldırır.

---

## 5. Q5 — Oda Numarasına Göre Arama (`oda.oda_no`)

**Kullanıldığı yer:** Oda numarası tekillik denetimi (`uq_oda_oda_no`), oda arama/doğrulama ve yönetici oda ekleme/güncelleme işlemleri (ders şartnamesi zorunlu indeks sütunu).  
**Ölçüm Şeması:** `otel_db` (`oda` = 20 satır)  
**İndeks:** `uq_oda_oda_no (oda_no)` (`UNIQUE`, `BTREE`, `Cardinality = 20`)

### İndeksli (Varsayılan Plan — `type = const`, `key = uq_oda_oda_no`)
```sql
EXPLAIN
SELECT o.id, o.oda_no, o.kat, o.oda_tipi_id, o.durum
  FROM oda o
 WHERE o.oda_no = '203';
```
```text
id=1 | select_type=SIMPLE | table=o | type=const | possible_keys=uq_oda_oda_no | key=uq_oda_oda_no | key_len=42 | ref=const | rows=1 | filtered=100.00
```
```sql
EXPLAIN ANALYZE
SELECT o.id, o.oda_no, o.kat, o.oda_tipi_id, o.durum
  FROM oda o
 WHERE o.oda_no = '203';
```
```text
-> Rows fetched before execution  (cost=0..0 rows=1) (actual time=84e-6..125e-6 rows=1 loops=1)
```

### İndekssiz (`IGNORE INDEX`)
```sql
EXPLAIN ANALYZE
SELECT o.id, o.oda_no, o.kat, o.oda_tipi_id, o.durum
  FROM oda o IGNORE INDEX (uq_oda_oda_no)
 WHERE o.oda_no = '203';
```
```text
-> Filter: (o.oda_no = '203')  (cost=2.25 rows=1) (actual time=0.0272..0.0317 rows=1 loops=1)
    -> Table scan on o  (cost=2.25 rows=20) (actual time=0.022..0.0273 rows=20 loops=1)
```

**Analiz:** `uq_oda_oda_no` benzersiz B-Tree indeksi sayesinde MySQL sorguyu `const` erişim türüyle yürütme öncesinde tek satır okuyarak çözer (`cost=0..0`, `rows=1`, `0.000125 ms`). İndeks devre dışı bırakıldığında 20 satırın tamamı taranır (`Table scan`, `cost=2.25`, `0.0317 ms`).

---

## 6. Q6 — Misafir E-posta Adresine Göre Arama (`misafir.eposta`)

**Kullanıldığı yer:** Misafir kayıt/e-posta tekillik denetimi (`uq_misafir_eposta`) ve e-posta ile misafir erişimi (ders şartnamesi zorunlu indeks sütunu).  
**Ölçüm Şeması:** `otel_db` (`misafir` = 50 satır)  
**İndeks:** `uq_misafir_eposta (eposta)` (`UNIQUE`, `BTREE`, `Cardinality = 50`)

### İndeksli (Varsayılan Plan — `type = const`, `key = uq_misafir_eposta`)
```sql
EXPLAIN
SELECT m.id, m.ad, m.soyad, m.telefon, m.eposta
  FROM misafir m
 WHERE m.eposta = 'misafir25@ornek.com';
```
```text
id=1 | select_type=SIMPLE | table=m | type=const | possible_keys=uq_misafir_eposta | key=uq_misafir_eposta | key_len=482 | ref=const | rows=1 | filtered=100.00
```
```sql
EXPLAIN ANALYZE
SELECT m.id, m.ad, m.soyad, m.telefon, m.eposta
  FROM misafir m
 WHERE m.eposta = 'misafir25@ornek.com';
```
```text
-> Rows fetched before execution  (cost=0..0 rows=1) (actual time=42e-6..84e-6 rows=1 loops=1)
```

### İndekssiz (`IGNORE INDEX`)
```sql
EXPLAIN ANALYZE
SELECT m.id, m.ad, m.soyad, m.telefon, m.eposta
  FROM misafir m IGNORE INDEX (uq_misafir_eposta)
 WHERE m.eposta = 'misafir25@ornek.com';
```
```text
-> Filter: (m.eposta = 'misafir25@ornek.com')  (cost=5.25 rows=1) (actual time=0.0365..0.0558 rows=1 loops=1)
    -> Table scan on m  (cost=5.25 rows=50) (actual time=0.0168..0.0448 rows=50 loops=1)
```

**Analiz:** `uq_misafir_eposta` benzersiz B-Tree indeksi ile MySQL `const` araması yaparak tek satıra doğrudan erişir (`cost=0..0`, `rows=1`, `0.000084 ms`). İndeks yoksayıldığında 50 misafir satırının tamamı taranır (`Table scan`, `cost=5.25`, `0.0558 ms`). Not: `const` erişimde satır optimizasyon aşamasında çekildiği için yürütme maliyeti `0.00` raporlanır; veri hacmi arttıkça B-Tree erişimi `O(log n)` kalırken tam tablo taraması `O(n)` büyür.
