SET NAMES utf8mb4;
-- 02_functions_procedures.sql
USE otel_db;
DELIMITER $$

-- Gece-bazlı oda ücreti: [p_giris, p_cikis) aralığındaki her gece için sezon fiyatı, yoksa temel fiyat
CREATE FUNCTION fn_oda_ucreti(p_oda_tipi_id INT UNSIGNED, p_giris DATE, p_cikis DATE)
RETURNS DECIMAL(10,2)
READS SQL DATA
BEGIN
  DECLARE v_toplam DECIMAL(10,2);
  IF p_giris IS NULL OR p_cikis IS NULL OR p_cikis <= p_giris THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50002, MESSAGE_TEXT = 'ERR_GECERSIZ_TARIH: cikis tarihi giris tarihinden sonra olmali';
  END IF;
  WITH RECURSIVE geceler (gece) AS (
    SELECT p_giris
    UNION ALL
    SELECT gece + INTERVAL 1 DAY FROM geceler WHERE gece + INTERVAL 1 DAY < p_cikis
  )
  SELECT COALESCE(SUM(COALESCE(
           (SELECT sf.gecelik_fiyat FROM sezon_fiyati sf
             WHERE sf.oda_tipi_id = p_oda_tipi_id
               AND g.gece BETWEEN sf.baslangic_tarihi AND sf.bitis_tarihi
             ORDER BY sf.baslangic_tarihi DESC LIMIT 1),
           ot.temel_fiyat)), 0)
    INTO v_toplam
    FROM geceler g
    JOIN oda_tipi ot ON ot.id = p_oda_tipi_id;
  RETURN v_toplam;
END$$

-- Rezervasyon iş kuralı kontrolü (BEFORE INSERT/UPDATE trigger'larından çağrılır)
CREATE PROCEDURE sp_rezervasyon_kontrol(
  IN p_rezervasyon_id INT UNSIGNED,   -- INSERT'te NULL
  IN p_oda_id INT UNSIGNED,
  IN p_giris DATE,
  IN p_cikis DATE,
  IN p_kisi TINYINT UNSIGNED,
  IN p_yeni_kayit BOOLEAN)
BEGIN
  DECLARE v_kapasite TINYINT UNSIGNED;
  DECLARE v_oda_durum VARCHAR(12);
  DECLARE v_cakisan INT UNSIGNED DEFAULT NULL;
  DECLARE v_msg VARCHAR(255);

  -- 1) Oda satırını kilitle: aynı oda için eşzamanlı rezervasyonları sıraya sokar (yarış koşulu önlemi)
  SELECT ot.kapasite, o.durum INTO v_kapasite, v_oda_durum
    FROM oda o JOIN oda_tipi ot ON ot.id = o.oda_tipi_id
   WHERE o.id = p_oda_id
   FOR UPDATE;

  IF v_kapasite IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50004, MESSAGE_TEXT = 'ERR_ODA_BULUNAMADI: oda mevcut degil';
  END IF;
  IF p_kisi > v_kapasite THEN
    SET v_msg = CONCAT('ERR_KAPASITE_ASIMI: oda kapasitesi ', v_kapasite, ' kisi');
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50003, MESSAGE_TEXT = v_msg;
  END IF;
  IF p_yeni_kayit AND v_oda_durum = 'BAKIMDA' THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50005, MESSAGE_TEXT = 'ERR_ODA_BAKIMDA: bakimdaki odaya rezervasyon yapilamaz';
  END IF;

  -- 2) Çakışma: [giris, cikis) yarı-açık aralık. Kilitli okuma (FOR SHARE) her zaman son commit'li veriyi görür.
  SELECT r.id INTO v_cakisan
    FROM rezervasyon r
   WHERE r.oda_id = p_oda_id
     AND r.durum <> 'IPTAL'
     AND (p_rezervasyon_id IS NULL OR r.id <> p_rezervasyon_id)
     AND p_giris < r.cikis_tarihi
     AND p_cikis > r.giris_tarihi
   LIMIT 1
   FOR SHARE;

  IF v_cakisan IS NOT NULL THEN
    SET v_msg = CONCAT('ERR_CAKISMA: oda bu tarihlerde dolu (cakisan rezervasyon #', v_cakisan, ')');
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50001, MESSAGE_TEXT = v_msg;
  END IF;
END$$

-- SP-1: Boş oda arama
CREATE PROCEDURE sp_bos_odalar(
  IN p_giris DATE,
  IN p_cikis DATE,
  IN p_oda_tipi_id INT UNSIGNED,   -- NULL = tüm tipler
  IN p_kisi TINYINT UNSIGNED)
BEGIN
  IF p_giris IS NULL OR p_cikis IS NULL OR p_cikis <= p_giris THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50002, MESSAGE_TEXT = 'ERR_GECERSIZ_TARIH: cikis tarihi giris tarihinden sonra olmali';
  END IF;
  IF DATEDIFF(p_cikis, p_giris) > 30 THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50006, MESSAGE_TEXT = 'ERR_SURE_ASIMI: en fazla 30 gece';
  END IF;

  SELECT o.id          AS oda_id,
         o.oda_no,
         o.kat,
         ot.id         AS oda_tipi_id,
         ot.tip_adi,
         ot.kapasite,
         DATEDIFF(p_cikis, p_giris)              AS gece_sayisi,
         fn_oda_ucreti(ot.id, p_giris, p_cikis)  AS toplam_tutar
    FROM oda o
    JOIN oda_tipi ot ON ot.id = o.oda_tipi_id
   WHERE o.durum <> 'BAKIMDA'
     AND (p_oda_tipi_id IS NULL OR ot.id = p_oda_tipi_id)
     AND ot.kapasite >= COALESCE(p_kisi, 1)
     AND NOT EXISTS (
           SELECT 1 FROM rezervasyon r
            WHERE r.oda_id = o.id
              AND r.durum <> 'IPTAL'
              AND p_giris < r.cikis_tarihi
              AND p_cikis > r.giris_tarihi)
   ORDER BY toplam_tutar, o.oda_no;
END$$

-- SP-2: Konaklama toplam tutarı (sezon fiyatları + ek hizmetler). Sadece OUT parametre döner (result set yok).
CREATE PROCEDURE sp_konaklama_tutar(
  IN  p_konaklama_id INT UNSIGNED,
  OUT p_oda_tutari    DECIMAL(10,2),
  OUT p_hizmet_tutari DECIMAL(10,2),
  OUT p_toplam        DECIMAL(10,2),
  OUT p_odenen        DECIMAL(10,2))
BEGIN
  DECLARE v_tip INT UNSIGNED;
  DECLARE v_giris DATE;
  DECLARE v_cikis DATE;

  SELECT o.oda_tipi_id, r.giris_tarihi, r.cikis_tarihi
    INTO v_tip, v_giris, v_cikis
    FROM konaklama k
    JOIN rezervasyon r ON r.id = k.rezervasyon_id
    JOIN oda o ON o.id = r.oda_id
   WHERE k.id = p_konaklama_id;

  IF v_tip IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50040, MESSAGE_TEXT = 'ERR_KONAKLAMA_BULUNAMADI: konaklama mevcut degil';
  END IF;

  SET p_oda_tutari = fn_oda_ucreti(v_tip, v_giris, v_cikis);
  SELECT COALESCE(SUM(kh.adet * kh.birim_fiyat), 0) INTO p_hizmet_tutari
    FROM konaklama_hizmeti kh WHERE kh.konaklama_id = p_konaklama_id;
  SELECT COALESCE(SUM(od.tutar), 0) INTO p_odenen
    FROM odeme od WHERE od.konaklama_id = p_konaklama_id;
  SET p_toplam = p_oda_tutari + p_hizmet_tutari;
END$$

-- SP-3: Aylık doluluk ve gelir raporu (12 satır)
CREATE PROCEDURE sp_aylik_rapor(IN p_yil SMALLINT UNSIGNED)
BEGIN
  DECLARE v_oda_sayisi INT;
  IF p_yil IS NULL OR p_yil < 2000 OR p_yil > 2100 THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50007, MESSAGE_TEXT = 'ERR_GECERSIZ_YIL: yil 2000-2100 araliginda olmali';
  END IF;
  SELECT COUNT(*) INTO v_oda_sayisi FROM oda;

  WITH RECURSIVE aylar (ay) AS (
    SELECT 1 UNION ALL SELECT ay + 1 FROM aylar WHERE ay < 12
  ),
  ay_sinir AS (
    SELECT ay,
           MAKEDATE(p_yil, 1) + INTERVAL (ay - 1) MONTH AS ay_basi,
           MAKEDATE(p_yil, 1) + INTERVAL ay MONTH       AS sonraki_ay_basi
      FROM aylar
  )
  SELECT a.ay,
         DAY(LAST_DAY(a.ay_basi))                         AS gun_sayisi,
         v_oda_sayisi * DAY(LAST_DAY(a.ay_basi))          AS kapasite_gece,
         COALESCE((SELECT SUM(GREATEST(0, DATEDIFF(LEAST(r.cikis_tarihi, a.sonraki_ay_basi),
                                                   GREATEST(r.giris_tarihi, a.ay_basi))))
                     FROM rezervasyon r
                    WHERE r.durum IN ('ONAYLI','TAMAMLANDI')
                      AND r.giris_tarihi < a.sonraki_ay_basi
                      AND r.cikis_tarihi > a.ay_basi), 0)  AS dolu_gece,
         ROUND(100 * COALESCE((SELECT SUM(GREATEST(0, DATEDIFF(LEAST(r.cikis_tarihi, a.sonraki_ay_basi),
                                                               GREATEST(r.giris_tarihi, a.ay_basi))))
                                 FROM rezervasyon r
                                WHERE r.durum IN ('ONAYLI','TAMAMLANDI')
                                  AND r.giris_tarihi < a.sonraki_ay_basi
                                  AND r.cikis_tarihi > a.ay_basi), 0)
               / NULLIF(v_oda_sayisi * DAY(LAST_DAY(a.ay_basi)), 0), 2) AS doluluk_orani,
         (SELECT COUNT(*) FROM odeme od
           WHERE od.odeme_zamani >= a.ay_basi AND od.odeme_zamani < a.sonraki_ay_basi) AS odeme_adedi,
         COALESCE((SELECT SUM(od.tutar) FROM odeme od
           WHERE od.odeme_zamani >= a.ay_basi AND od.odeme_zamani < a.sonraki_ay_basi), 0) AS gelir
    FROM ay_sinir a
   ORDER BY a.ay;
END$$

-- Check-in
CREATE PROCEDURE sp_checkin(
  IN  p_rezervasyon_id INT UNSIGNED,
  IN  p_personel_id    INT UNSIGNED,
  OUT p_konaklama_id   INT UNSIGNED)
BEGIN
  DECLARE v_durum VARCHAR(12);
  DECLARE v_giris DATE;
  DECLARE v_cikis DATE;
  DECLARE v_oda_id INT UNSIGNED;
  DECLARE v_oda_durum VARCHAR(12);
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  START TRANSACTION;
  SELECT r.durum, r.giris_tarihi, r.cikis_tarihi, r.oda_id
    INTO v_durum, v_giris, v_cikis, v_oda_id
    FROM rezervasyon r WHERE r.id = p_rezervasyon_id FOR UPDATE;

  IF v_durum IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50030, MESSAGE_TEXT = 'ERR_REZERVASYON_BULUNAMADI: rezervasyon mevcut degil';
  END IF;
  IF v_durum <> 'ONAYLI' THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50031, MESSAGE_TEXT = 'ERR_REZERVASYON_ONAYSIZ: sadece ONAYLI rezervasyona check-in yapilir';
  END IF;
  IF CURDATE() < v_giris OR CURDATE() >= v_cikis THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50032, MESSAGE_TEXT = 'ERR_CHECKIN_TARIHI: bugun rezervasyon tarih araliginda degil';
  END IF;
  IF EXISTS (SELECT 1 FROM konaklama k WHERE k.rezervasyon_id = p_rezervasyon_id) THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50033, MESSAGE_TEXT = 'ERR_ZATEN_CHECKIN: bu rezervasyon icin check-in yapilmis';
  END IF;
  SELECT o.durum INTO v_oda_durum FROM oda o WHERE o.id = v_oda_id FOR UPDATE;
  IF v_oda_durum <> 'BOS' THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50034, MESSAGE_TEXT = 'ERR_ODA_HAZIR_DEGIL: oda durumu BOS degil';
  END IF;

  INSERT INTO konaklama (rezervasyon_id, giris_zamani, giris_personel_id)
  VALUES (p_rezervasyon_id, NOW(), p_personel_id);       -- trg_konaklama_ai -> oda DOLU
  SET p_konaklama_id = LAST_INSERT_ID();
  COMMIT;
END$$

-- TRANSACTION: Check-out
CREATE PROCEDURE sp_checkout(
  IN  p_konaklama_id INT UNSIGNED,
  IN  p_personel_id  INT UNSIGNED,
  IN  p_tutar        DECIMAL(10,2),
  IN  p_odeme_turu   VARCHAR(5),
  OUT p_odeme_id     INT UNSIGNED)
BEGIN
  DECLARE v_rezervasyon_id INT UNSIGNED;
  DECLARE v_cikis DATETIME;
  DECLARE v_oda DECIMAL(10,2);
  DECLARE v_hizmet DECIMAL(10,2);
  DECLARE v_toplam DECIMAL(10,2);
  DECLARE v_odenen DECIMAL(10,2);
  DECLARE v_msg VARCHAR(255);
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;          -- trigger etkileri (oda TEMIZLIKTE, islem_log satırları) dahil her şey geri alınır
    RESIGNAL;          -- orijinal hata kodu/mesajı çağırana aynen iletilir
  END;

  START TRANSACTION;

  -- Adım 0: konaklamayı kilitle ve doğrula
  SELECT k.rezervasyon_id, k.cikis_zamani INTO v_rezervasyon_id, v_cikis
    FROM konaklama k WHERE k.id = p_konaklama_id FOR UPDATE;
  IF v_rezervasyon_id IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50040, MESSAGE_TEXT = 'ERR_KONAKLAMA_BULUNAMADI: konaklama mevcut degil';
  END IF;
  IF v_cikis IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50041, MESSAGE_TEXT = 'ERR_ZATEN_CHECKOUT: bu konaklama icin check-out yapilmis';
  END IF;

  -- Adım 1: konaklamayı kapat  (trg_konaklama_au -> oda.durum = 'TEMIZLIKTE')
  UPDATE konaklama
     SET cikis_zamani = GREATEST(NOW(), giris_zamani + INTERVAL 1 SECOND),
         cikis_personel_id = p_personel_id
   WHERE id = p_konaklama_id;

  -- Adım 2: ödemeyi kaydet  (trg_odeme_ai -> islem_log)
  INSERT INTO odeme (konaklama_id, tutar, odeme_turu, odeme_zamani)
  VALUES (p_konaklama_id, p_tutar, p_odeme_turu, NOW());
  SET p_odeme_id = LAST_INSERT_ID();

  -- Adım 3: hesap kapanışını doğrula (ödenen toplam == borç)
  CALL sp_konaklama_tutar(p_konaklama_id, v_oda, v_hizmet, v_toplam, v_odenen);
  IF v_odenen <> v_toplam THEN
    SET v_msg = CONCAT('ERR_ODEME_TUTARI: odenmesi gereken ', v_toplam - (v_odenen - p_tutar), ', gelen ', p_tutar);
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50042, MESSAGE_TEXT = v_msg;
  END IF;

  -- Adım 4: rezervasyonu tamamla  (trg_rezervasyon_au -> islem_log)
  UPDATE rezervasyon SET durum = 'TAMAMLANDI' WHERE id = v_rezervasyon_id;

  COMMIT;
END$$

DELIMITER ;
