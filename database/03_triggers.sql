SET NAMES utf8mb4;
-- 03_triggers.sql
USE otel_db;
DELIMITER $$

-- T1: Çakışma / kapasite engeli
CREATE TRIGGER trg_rezervasyon_bi BEFORE INSERT ON rezervasyon FOR EACH ROW
BEGIN
  IF NEW.durum <> 'IPTAL' THEN
    CALL sp_rezervasyon_kontrol(NULL, NEW.oda_id, NEW.giris_tarihi, NEW.cikis_tarihi, NEW.kisi_sayisi, TRUE);
  END IF;
END$$

CREATE TRIGGER trg_rezervasyon_bu BEFORE UPDATE ON rezervasyon FOR EACH ROW
BEGIN
  IF OLD.durum = 'IPTAL' AND NEW.durum <> 'IPTAL' THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50008, MESSAGE_TEXT = 'ERR_IPTAL_GERI_ALINAMAZ: iptal edilmis rezervasyon yeniden acilamaz';
  END IF;
  IF NEW.durum <> 'IPTAL'
     AND (NEW.oda_id <> OLD.oda_id OR NEW.giris_tarihi <> OLD.giris_tarihi
          OR NEW.cikis_tarihi <> OLD.cikis_tarihi OR NEW.kisi_sayisi <> OLD.kisi_sayisi) THEN
    CALL sp_rezervasyon_kontrol(NEW.id, NEW.oda_id, NEW.giris_tarihi, NEW.cikis_tarihi, NEW.kisi_sayisi, FALSE);
  END IF;
END$$

-- T2: Oda durumu (check-in -> DOLU, check-out -> TEMIZLIKTE). Kendi tablosunu DEĞİL, oda tablosunu günceller.
CREATE TRIGGER trg_konaklama_ai AFTER INSERT ON konaklama FOR EACH ROW
BEGIN
  IF NEW.cikis_zamani IS NULL THEN
    UPDATE oda o JOIN rezervasyon r ON r.oda_id = o.id
       SET o.durum = 'DOLU'
     WHERE r.id = NEW.rezervasyon_id;
  END IF;
END$$

CREATE TRIGGER trg_konaklama_au AFTER UPDATE ON konaklama FOR EACH ROW
BEGIN
  IF OLD.cikis_zamani IS NULL AND NEW.cikis_zamani IS NOT NULL THEN
    UPDATE oda o JOIN rezervasyon r ON r.oda_id = o.id
       SET o.durum = 'TEMIZLIKTE'
     WHERE r.id = NEW.rezervasyon_id;
  END IF;
END$$

-- T2b: Temizlik kaydı -> oda BOS / BAKIMDA
CREATE TRIGGER trg_temizlik_ai AFTER INSERT ON temizlik_kaydi FOR EACH ROW
BEGIN
  UPDATE oda SET durum = IF(NEW.durum = 'TAMAMLANDI', 'BOS', 'BAKIMDA')
   WHERE id = NEW.oda_id AND durum <> 'DOLU';
END$$

-- T3: IslemLog — rezervasyon
CREATE TRIGGER trg_rezervasyon_ai AFTER INSERT ON rezervasyon FOR EACH ROW
BEGIN
  INSERT INTO islem_log (tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici)
  VALUES ('rezervasyon', 'INSERT', NEW.id, NULL,
          JSON_OBJECT('misafir_id', NEW.misafir_id, 'oda_id', NEW.oda_id, 'giris_tarihi', NEW.giris_tarihi,
                      'cikis_tarihi', NEW.cikis_tarihi, 'kisi_sayisi', NEW.kisi_sayisi, 'durum', NEW.durum),
          USER());
END$$

CREATE TRIGGER trg_rezervasyon_au AFTER UPDATE ON rezervasyon FOR EACH ROW
BEGIN
  INSERT INTO islem_log (tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici)
  VALUES ('rezervasyon', 'UPDATE', NEW.id,
          JSON_OBJECT('oda_id', OLD.oda_id, 'giris_tarihi', OLD.giris_tarihi, 'cikis_tarihi', OLD.cikis_tarihi,
                      'kisi_sayisi', OLD.kisi_sayisi, 'durum', OLD.durum),
          JSON_OBJECT('oda_id', NEW.oda_id, 'giris_tarihi', NEW.giris_tarihi, 'cikis_tarihi', NEW.cikis_tarihi,
                      'kisi_sayisi', NEW.kisi_sayisi, 'durum', NEW.durum),
          USER());
END$$

CREATE TRIGGER trg_rezervasyon_ad AFTER DELETE ON rezervasyon FOR EACH ROW
BEGIN
  INSERT INTO islem_log (tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici)
  VALUES ('rezervasyon', 'DELETE', OLD.id,
          JSON_OBJECT('misafir_id', OLD.misafir_id, 'oda_id', OLD.oda_id, 'giris_tarihi', OLD.giris_tarihi,
                      'cikis_tarihi', OLD.cikis_tarihi, 'durum', OLD.durum),
          NULL, USER());
END$$

-- T3: IslemLog — odeme
CREATE TRIGGER trg_odeme_ai AFTER INSERT ON odeme FOR EACH ROW
BEGIN
  INSERT INTO islem_log (tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici)
  VALUES ('odeme', 'INSERT', NEW.id, NULL,
          JSON_OBJECT('konaklama_id', NEW.konaklama_id, 'tutar', NEW.tutar, 'odeme_turu', NEW.odeme_turu,
                      'odeme_zamani', NEW.odeme_zamani),
          USER());
END$$

CREATE TRIGGER trg_odeme_au AFTER UPDATE ON odeme FOR EACH ROW
BEGIN
  INSERT INTO islem_log (tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici)
  VALUES ('odeme', 'UPDATE', NEW.id,
          JSON_OBJECT('tutar', OLD.tutar, 'odeme_turu', OLD.odeme_turu),
          JSON_OBJECT('tutar', NEW.tutar, 'odeme_turu', NEW.odeme_turu),
          USER());
END$$

CREATE TRIGGER trg_odeme_ad AFTER DELETE ON odeme FOR EACH ROW
BEGIN
  INSERT INTO islem_log (tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici)
  VALUES ('odeme', 'DELETE', OLD.id,
          JSON_OBJECT('konaklama_id', OLD.konaklama_id, 'tutar', OLD.tutar, 'odeme_turu', OLD.odeme_turu),
          NULL, USER());
END$$

-- T4: Sezon fiyatı aralıkları aynı oda tipi için çakışamaz (fiyat belirsizliğini önler)
CREATE TRIGGER trg_sezon_fiyati_bi BEFORE INSERT ON sezon_fiyati FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM sezon_fiyati s
              WHERE s.oda_tipi_id = NEW.oda_tipi_id
                AND NEW.baslangic_tarihi <= s.bitis_tarihi
                AND NEW.bitis_tarihi >= s.baslangic_tarihi) THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50010, MESSAGE_TEXT = 'ERR_SEZON_CAKISMA: bu oda tipi icin tarih araligi baska bir sezonla cakisiyor';
  END IF;
END$$

CREATE TRIGGER trg_sezon_fiyati_bu BEFORE UPDATE ON sezon_fiyati FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM sezon_fiyati s
              WHERE s.oda_tipi_id = NEW.oda_tipi_id
                AND s.id <> NEW.id
                AND NEW.baslangic_tarihi <= s.bitis_tarihi
                AND NEW.bitis_tarihi >= s.baslangic_tarihi) THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50010, MESSAGE_TEXT = 'ERR_SEZON_CAKISMA: bu oda tipi icin tarih araligi baska bir sezonla cakisiyor';
  END IF;
END$$

-- T5: Kapanmış konaklamaya ek hizmet eklenemez
CREATE TRIGGER trg_konaklama_hizmeti_bi BEFORE INSERT ON konaklama_hizmeti FOR EACH ROW
BEGIN
  DECLARE v_cikis DATETIME;
  DECLARE v_var INT DEFAULT 0;
  SELECT COUNT(*), MAX(cikis_zamani) INTO v_var, v_cikis FROM konaklama WHERE id = NEW.konaklama_id;
  IF v_var = 1 AND v_cikis IS NOT NULL AND NEW.tarih >= v_cikis THEN
    SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = 50020, MESSAGE_TEXT = 'ERR_KONAKLAMA_KAPALI: kapanmis konaklamaya hizmet eklenemez';
  END IF;
END$$

DELIMITER ;
