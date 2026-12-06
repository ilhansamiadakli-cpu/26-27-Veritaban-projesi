SET NAMES utf8mb4;
-- 40_checkout_tx_test.sql — Check-out TRANSACTION, ROLLBACK ve temizlik testleri (SPEC §5.10)
USE otel_db;

SELECT konaklama_id, rezervasyon_id INTO @x_kon, @x_rez
  FROM v_bugun_giris_cikis
 WHERE hareket = 'CIKIS' AND oda_no = '105'
 LIMIT 1;

SELECT '--- DB-X01: Elle ROLLBACK kaniti (beklenen: once TEMIZLIKTE, sonra DOLU) ---' AS test_baslik;
START TRANSACTION;
UPDATE konaklama SET cikis_zamani = NOW(), cikis_personel_id = 1 WHERE id = @x_kon;
SELECT durum AS tx_icinde_oda_105_durum FROM oda WHERE oda_no = '105';
ROLLBACK;
SELECT durum AS rollback_sonrasi_oda_105_durum FROM oda WHERE oda_no = '105';

SELECT '--- DB-X02: Yanlis tutarla sp_checkout (100.00) -> 50042 + atomik ROLLBACK kaniti ---' AS test_baslik;
SELECT COUNT(*) INTO @log_once FROM islem_log;
CALL sp_checkout(@x_kon, 1, 100.00, 'NAKIT', @o_hatali);
SELECT (SELECT cikis_zamani FROM konaklama WHERE id = @x_kon) AS cikis_zamani_null_olmali,
       (SELECT durum FROM oda WHERE oda_no = '105') AS oda_durum_dolu_olmali,
       (SELECT durum FROM rezervasyon WHERE id = @x_rez) AS rez_durum_onayli_olmali,
       (SELECT COUNT(*) FROM odeme WHERE konaklama_id = @x_kon) AS odeme_0_olmali,
       ((SELECT COUNT(*) FROM islem_log) - @log_once) AS log_fark_0_olmali;

SELECT '--- DB-X03: Dogru tutarla sp_checkout -> COMMIT kaniti ---' AS test_baslik;
SELECT COUNT(*) INTO @log_once_ok FROM islem_log;
CALL sp_konaklama_tutar(@x_kon, @x_oda, @x_hiz, @x_top, @x_ode);
CALL sp_checkout(@x_kon, 1, @x_top - @x_ode, 'KART', @o_ok);
SELECT @o_ok AS yeni_odeme_id,
       (SELECT durum FROM oda WHERE oda_no = '105') AS oda_durum_temizlikte_olmali,
       (SELECT durum FROM rezervasyon WHERE id = @x_rez) AS rez_durum_tamamlandi_olmali,
       (SELECT COUNT(*) FROM odeme WHERE konaklama_id = @x_kon) AS odeme_1_olmali,
       ((SELECT COUNT(*) FROM islem_log) - @log_once_ok) AS log_fark_2_olmali;

SELECT '--- DB-X04: Ayni konaklamaya tekrar sp_checkout (beklenen: ERROR 50041 ERR_ZATEN_CHECKOUT) ---' AS test_baslik;
CALL sp_checkout(@x_kon, 1, @x_top, 'KART', @o_tekrar);

SELECT '--- DB-X05: Kapanmis konaklamaya konaklama_hizmeti INSERT (beklenen: ERROR 50020 ERR_KONAKLAMA_KAPALI) ---' AS test_baslik;
INSERT INTO konaklama_hizmeti (konaklama_id, ek_hizmet_id, adet, birim_fiyat)
VALUES (@x_kon, 1, 1, 350.00);

SELECT '--- DB-X06: Oda 105 temizlik_kaydi (TAMAMLANDI) -> oda BOS ---' AS test_baslik;
SELECT id INTO @x_oda_id FROM oda WHERE oda_no = '105';
INSERT INTO temizlik_kaydi (oda_id, personel_id, durum) VALUES (@x_oda_id, 3, 'TAMAMLANDI');
SELECT oda_no, durum AS temizlik_sonrasi_durum FROM oda WHERE oda_no = '105';
