SET NAMES utf8mb4;
-- 20_trigger_test.sql — Trigger is kurallari ve islem_log testleri (SPEC §5.10)
USE otel_db;

SELECT '--- DB-T01: Oda 1 cakisan INSERT (CURDATE()+1 -> +3) (beklenen: ERROR 50001 ERR_CAKISMA) ---' AS test_baslik;
INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
VALUES (1, 1, CURDATE() + INTERVAL 1 DAY, CURDATE() + INTERVAL 3 DAY, 1, 'BEKLEMEDE');

SELECT '--- DB-T02: Oda 1 bitisik INSERT (CURDATE()+2 -> +4) (beklenen: basarili) ---' AS test_baslik;
INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
VALUES (1, 1, CURDATE() + INTERVAL 2 DAY, CURDATE() + INTERVAL 4 DAY, 1, 'BEKLEMEDE');
SET @t02_id = LAST_INSERT_ID();
SELECT @t02_id AS t02_rezervasyon_id;

SELECT '--- DB-T03: DB-T02 girisini CURDATE()+1 yapma UPDATE (beklenen: ERROR 50001 ERR_CAKISMA) ---' AS test_baslik;
UPDATE rezervasyon
   SET giris_tarihi = CURDATE() + INTERVAL 1 DAY
 WHERE id = @t02_id;

SELECT '--- DB-T04: DB-T02 IPTAL yap, ayni araliga yeni INSERT (beklenen: basarili) ---' AS test_baslik;
UPDATE rezervasyon SET durum = 'IPTAL' WHERE id = @t02_id;
INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
VALUES (2, 1, CURDATE() + INTERVAL 2 DAY, CURDATE() + INTERVAL 4 DAY, 1, 'BEKLEMEDE');
SET @t04_id = LAST_INSERT_ID();
SELECT @t04_id AS t04_rezervasyon_id;

SELECT '--- DB-T05: DB-T02 IPTAL -> ONAYLI geri acma (beklenen: ERROR 50008 ERR_IPTAL_GERI_ALINAMAZ) ---' AS test_baslik;
UPDATE rezervasyon SET durum = 'ONAYLI' WHERE id = @t02_id;

SELECT '--- DB-T06: Oda 2 (Standart, kapasite 2) kisi_sayisi=3 INSERT (beklenen: ERROR 50003 ERR_KAPASITE_ASIMI) ---' AS test_baslik;
INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
VALUES (1, 2, CURDATE() + INTERVAL 2 DAY, CURDATE() + INTERVAL 4 DAY, 3, 'BEKLEMEDE');

SELECT '--- DB-T07: Oda 18 (BAKIMDA) INSERT (beklenen: ERROR 50005 ERR_ODA_BAKIMDA) ---' AS test_baslik;
INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
VALUES (1, 18, CURDATE() + INTERVAL 60 DAY, CURDATE() + INTERVAL 62 DAY, 1, 'BEKLEMEDE');

SELECT '--- DB-T08: cikis = giris INSERT (beklenen: ERROR 3819 ck_rezervasyon_tarih) ---' AS test_baslik;
INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
VALUES (1, 1, CURDATE() + INTERVAL 60 DAY, CURDATE() + INTERVAL 60 DAY, 1, 'BEKLEMEDE');

SELECT '--- DB-T09: Standart icin yaz sezonuyla cakisan sezon INSERT (beklenen: ERROR 50010 ERR_SEZON_CAKISMA) ---' AS test_baslik;
INSERT INTO sezon_fiyati (oda_tipi_id, sezon_adi, baslangic_tarihi, bitis_tarihi, gecelik_fiyat)
VALUES (1, 'Cakisan Yaz', MAKEDATE(YEAR(CURDATE()), 1) + INTERVAL 6 MONTH, MAKEDATE(YEAR(CURDATE()), 1) + INTERVAL 6 MONTH + INTERVAL 10 DAY, 2000.00);

SELECT '--- DB-T10: islem_log son satirlar (beklenen: T02 INSERT, T04 UPDATE BEKLEMEDE->IPTAL, T04 INSERT) ---' AS test_baslik;
SELECT id, tablo_adi, islem, kayit_id,
       JSON_UNQUOTE(JSON_EXTRACT(eski_deger, '$.durum')) AS eski_durum,
       JSON_UNQUOTE(JSON_EXTRACT(yeni_deger, '$.durum')) AS yeni_durum,
       db_kullanici
  FROM islem_log
 ORDER BY id;
