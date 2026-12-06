SET NAMES utf8mb4;
-- 10_schema_test.sql — Şema, seed sayıları ve CHECK / UNIQUE / FK kısıt testleri (SPEC §5.10)
USE otel_db;

SELECT '--- DB-S01: Tablo sayisi (beklenen: 13) ---' AS test_baslik;
SELECT COUNT(*) AS tablo_sayisi
  FROM information_schema.tables
 WHERE table_schema = 'otel_db'
   AND table_type = 'BASE TABLE';

SELECT '--- DB-S02: Trigger, function, procedure, view sayilari (beklenen: 14, 1, 6, 4) ---' AS test_baslik;
SELECT (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema = 'otel_db') AS trigger_sayisi,
       (SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema = 'otel_db' AND routine_type = 'FUNCTION') AS function_sayisi,
       (SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema = 'otel_db' AND routine_type = 'PROCEDURE') AS procedure_sayisi,
       (SELECT COUNT(*) FROM information_schema.views WHERE table_schema = 'otel_db') AS view_sayisi;

SELECT '--- DB-S03: Seed sayilari (beklenen: 20, 50, 200, 138, 128, 144, 129, 18) ---' AS test_baslik;
SELECT (SELECT COUNT(*) FROM oda) AS oda,
       (SELECT COUNT(*) FROM misafir) AS misafir,
       (SELECT COUNT(*) FROM rezervasyon) AS rezervasyon,
       (SELECT COUNT(*) FROM konaklama) AS konaklama,
       (SELECT COUNT(*) FROM odeme) AS odeme,
       (SELECT COUNT(*) FROM konaklama_hizmeti) AS konaklama_hizmeti,
       (SELECT COUNT(*) FROM temizlik_kaydi) AS temizlik_kaydi,
       (SELECT COUNT(*) FROM sezon_fiyati) AS sezon_fiyati;

SELECT '--- DB-S04: Rezervasyon durum dagilimi (TAMAMLANDI 128, ONAYLI 47, IPTAL 13, BEKLEMEDE 12) ---' AS test_baslik;
SELECT durum, COUNT(*) AS adet
  FROM rezervasyon
 GROUP BY durum
 ORDER BY adet DESC, durum ASC;

SELECT '--- DB-S05: Oda durum dagilimi (BOS 8, DOLU 10, BAKIMDA 1, TEMIZLIKTE 1) ---' AS test_baslik;
SELECT durum, COUNT(*) AS adet
  FROM oda
 GROUP BY durum
 ORDER BY adet DESC, durum ASC;

SELECT '--- DB-S06: islem_log satir sayisi (beklenen: 0) ---' AS test_baslik;
SELECT COUNT(*) AS log_sayisi FROM islem_log;

SELECT '--- DB-S07: CHECK ihlali — gecersiz TC kimlik (beklenen: ERROR 3819 ck_misafir_tc) ---' AS test_baslik;
INSERT INTO misafir (ad, soyad, kimlik_turu, kimlik_no, telefon, eposta, dogum_tarihi)
VALUES ('Test', 'Kullanici', 'TC', '01234567890', '05559998877', 'tc.hata@ornek.com', '1995-01-01');

SELECT '--- DB-S08: CHECK ihlali — kullanici rol/baglanti uyumsuzlugu (beklenen: ERROR 3819 ck_kullanici_baglanti) ---' AS test_baslik;
INSERT INTO kullanici (kullanici_adi, sifre_hash, rol, misafir_id, personel_id)
VALUES ('hatali_rol', '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'MISAFIR', NULL, 1);

SELECT '--- DB-S09: UNIQUE ihlali — ayni oda_no (beklenen: ERROR 1062 uq_oda_oda_no) ---' AS test_baslik;
INSERT INTO oda (oda_no, kat, oda_tipi_id) VALUES ('101', 1, 1);

SELECT '--- DB-S10: FK ihlali — olmayan oda_tipi_id (beklenen: ERROR 1452 fk_oda_oda_tipi) ---' AS test_baslik;
INSERT INTO oda (oda_no, kat, oda_tipi_id) VALUES ('999', 9, 999);

SELECT '--- DB-S11: FK RESTRICT ihlali — kullanilan ek_hizmet silme (beklenen: ERROR 1451) ---' AS test_baslik;
DELETE FROM ek_hizmet WHERE hizmet_adi = 'Kahvaltı';
