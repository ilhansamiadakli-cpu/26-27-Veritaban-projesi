SET NAMES utf8mb4;
-- 30_procedure_view_test.sql — Fonksiyon, stored procedure ve 4 view testleri (SPEC §5.10)
USE otel_db;

SELECT '--- DB-P01: v_bugun_giris_cikis (beklenen: 4 GIRIS 101-104 BEKLIYOR + 4 CIKIS 105,201-203 BEKLIYOR) ---' AS test_baslik;
SELECT hareket, rezervasyon_id, konaklama_id, oda_no, rezervasyon_durumu, islem_durumu
  FROM v_bugun_giris_cikis
 ORDER BY hareket, oda_no;

SELECT '--- DB-P02: v_oda_durum (beklenen: 20 satir, 10 aktif konaklama, 20 son_temizlik_tarihi dolu) ---' AS test_baslik;
SELECT COUNT(*) AS toplam_oda,
       COUNT(aktif_konaklama_id) AS aktif_konaklama_sayisi,
       COUNT(son_temizlik_tarihi) AS temizlik_tarihi_dolu
  FROM v_oda_durum;

SELECT '--- DB-P02b: v_rezervasyon_detay ve v_misafir_gecmis dogrulamasi ---' AS test_baslik;
SELECT (SELECT COUNT(*) FROM v_rezervasyon_detay) AS rez_detay_sayisi,
       (SELECT COUNT(*) FROM v_misafir_gecmis) AS misafir_gecmis_sayisi;

SELECT '--- DB-P03: sp_bos_odalar(CURDATE(), CURDATE()+2, NULL, 2) (beklenen: 9 oda) ---' AS test_baslik;
CALL sp_bos_odalar(CURDATE(), CURDATE() + INTERVAL 2 DAY, NULL, 2);

SELECT '--- DB-P04: fn_oda_ucreti 3 ornek (beklenen: 30000.00, 4500.00, 6750.00) ---' AS test_baslik;
SELECT fn_oda_ucreti(1, CONCAT(YEAR(CURDATE()), '-12-28'), CONCAT(YEAR(CURDATE()) + 1, '-01-08')) AS yilbasi_karisik,
       fn_oda_ucreti(1, '2030-03-01', '2030-03-04') AS sezon_yok_fallback,
       fn_oda_ucreti(1, CONCAT(YEAR(CURDATE()), '-08-27'), CONCAT(YEAR(CURDATE()), '-08-30')) AS yaz_sezonu;

SELECT '--- DB-P05: sp_aylik_rapor(YEAR(CURDATE())) (beklenen: 12 satir, en az 4 ayda dolu_gece>0 ve gelir>0) ---' AS test_baslik;
CALL sp_aylik_rapor(YEAR(CURDATE()));

SELECT '--- DB-P06: Oda 105 acik konaklamasi icin sp_konaklama_tutar (beklenen: toplam=oda+hizmet, odenen=0.00) ---' AS test_baslik;
SELECT konaklama_id INTO @p06_kon FROM v_bugun_giris_cikis WHERE hareket = 'CIKIS' AND oda_no = '105' LIMIT 1;
CALL sp_konaklama_tutar(@p06_kon, @p_oda, @p_hizmet, @p_toplam, @p_odenen);
SELECT @p06_kon AS konaklama_id, @p_oda AS oda_tutari, @p_hizmet AS hizmet_tutari,
       @p_toplam AS toplam, @p_odenen AS odenen,
       (@p_toplam = @p_oda + @p_hizmet AND @p_odenen = 0.00) AS kontrol_ok;

SELECT '--- DB-P07: Oda 101 sp_checkin basarili + ikinci cagri 50033 ---' AS test_baslik;
SELECT rezervasyon_id INTO @p07_rez FROM v_bugun_giris_cikis WHERE hareket = 'GIRIS' AND oda_no = '101' LIMIT 1;
CALL sp_checkin(@p07_rez, 1, @p07_kon);
SELECT @p07_rez AS rezervasyon_id, @p07_kon AS yeni_konaklama_id,
       (SELECT durum FROM oda WHERE oda_no = '101') AS oda_101_durum;
CALL sp_checkin(@p07_rez, 1, @p07_kon_tekrar);

SELECT '--- DB-P08: Gelecek tarihli ONAYLI rezervasyona sp_checkin (beklenen: ERROR 50032 ERR_CHECKIN_TARIHI) ---' AS test_baslik;
SELECT id INTO @p08_rez FROM rezervasyon WHERE durum = 'ONAYLI' AND giris_tarihi > CURDATE() LIMIT 1;
CALL sp_checkin(@p08_rez, 1, @p08_kon);
