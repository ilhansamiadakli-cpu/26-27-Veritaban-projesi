SET NAMES utf8mb4;
-- 05_seed.sql — tarihler CURDATE()'e göre göreli üretilir (yükleme günü = "bugün")
USE otel_db;

INSERT INTO oda_tipi (id, tip_adi, kapasite, aciklama, temel_fiyat) VALUES
 (1, 'Standart', 2, 'Çift kişilik standart oda', 1500.00),
 (2, 'Deluxe',   3, 'Geniş, balkonlu oda',        2500.00),
 (3, 'Suit',     4, 'Salonlu suit',               4000.00);

INSERT INTO oda (oda_no, kat, oda_tipi_id)
WITH RECURSIVE n (i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 20)
SELECT CONCAT(FLOOR((i - 1) / 5) + 1, '0', ((i - 1) % 5) + 1),
       FLOOR((i - 1) / 5) + 1,
       CASE WHEN i <= 10 THEN 1 WHEN i <= 15 THEN 2 ELSE 3 END
  FROM n;

-- Sezonlar: Yaz (01.06–31.08) ×1.5, Yılbaşı (20.12–05.01) ×2.0 ; Y-1, Y, Y+1 yılları için
INSERT INTO sezon_fiyati (oda_tipi_id, sezon_adi, baslangic_tarihi, bitis_tarihi, gecelik_fiyat)
WITH RECURSIVE yillar (y) AS (SELECT YEAR(CURDATE()) - 1 UNION ALL SELECT y + 1 FROM yillar WHERE y < YEAR(CURDATE()) + 1)
SELECT ot.id, CONCAT('Yaz ', y.y), MAKEDATE(y.y, 1) + INTERVAL 5 MONTH, MAKEDATE(y.y, 1) + INTERVAL 8 MONTH - INTERVAL 1 DAY, ot.temel_fiyat * 1.5
  FROM oda_tipi ot CROSS JOIN yillar y
UNION ALL
SELECT ot.id, CONCAT('Yılbaşı ', y.y), MAKEDATE(y.y, 1) + INTERVAL 11 MONTH + INTERVAL 19 DAY, MAKEDATE(y.y + 1, 1) + INTERVAL 4 DAY, ot.temel_fiyat * 2.0
  FROM oda_tipi ot CROSS JOIN yillar y;

INSERT INTO ek_hizmet (hizmet_adi, birim_fiyat) VALUES
 ('Kahvaltı', 350.00), ('Spa', 900.00), ('Otopark', 200.00), ('Oda Servisi', 450.00), ('Çamaşırhane', 250.00);

INSERT INTO personel (id, ad, soyad, gorev, ise_giris_tarihi) VALUES
 (1, 'Ayşe',   'Demir',  'RESEPSIYON',    '2022-03-01'),
 (2, 'Mehmet', 'Kaya',   'RESEPSIYON',    '2023-06-15'),
 (3, 'Fatma',  'Şahin',  'KAT_GOREVLISI', '2021-09-01'),
 (4, 'Ali',    'Yıldız', 'KAT_GOREVLISI', '2024-01-10'),
 (5, 'Zeynep', 'Arslan', 'YONETICI',      '2020-02-01'),
 (6, 'Emre',   'Çelik',  'RESEPSIYON',    '2025-05-05');

INSERT INTO misafir (ad, soyad, kimlik_turu, kimlik_no, telefon, eposta, dogum_tarihi)
WITH RECURSIVE n (i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 50)
SELECT ELT(1 + (i - 1) % 10, 'Ahmet','Elif','Can','Merve','Burak','Selin','Kerem','Deniz','Oğuz','Ece'),
       ELT(1 + FLOOR((i - 1) / 10), 'Aydın','Öztürk','Koç','Polat','Erdem'),
       IF(i % 10 = 0, 'PASAPORT', 'TC'),
       IF(i % 10 = 0, CONCAT('U', LPAD(i * 7919, 8, '0')), CONCAT('1', LPAD(i * 104729, 10, '0'))),
       CONCAT('05', LPAD(300000000 + i * 1237, 9, '0')),
       CONCAT('misafir', LPAD(i, 2, '0'), '@ornek.com'),
       DATE('1960-01-01') + INTERVAL (i * 211) DAY
  FROM n;

-- Şifre (hepsi): Sifre123!
INSERT INTO kullanici (kullanici_adi, sifre_hash, rol, misafir_id, personel_id) VALUES
 ('yonetici',    '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'YONETICI',   NULL, 5),
 ('resepsiyon1', '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'RESEPSIYON', NULL, 1),
 ('resepsiyon2', '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'RESEPSIYON', NULL, 2),
 ('misafir01',   '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'MISAFIR', 1, NULL),
 ('misafir02',   '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'MISAFIR', 2, NULL),
 ('misafir03',   '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'MISAFIR', 3, NULL),
 ('misafir04',   '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'MISAFIR', 4, NULL),
 ('misafir05',   '$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq', 'MISAFIR', 5, NULL);

DELIMITER $$
CREATE PROCEDURE sp_seed_rezervasyon()
BEGIN
  DECLARE r INT DEFAULT 1;
  DECLARE k INT;
  DECLARE v_giris DATE;
  DECLARE v_gece INT;
  DECLARE v_durum VARCHAR(12);
  DECLARE v_kap INT;
  DECLARE v_rez INT UNSIGNED;
  DECLARE v_kon INT UNSIGNED;
  DECLARE v_acik BOOLEAN;
  DECLARE v_gz DATETIME;
  DECLARE v_cz DATETIME;

  WHILE r <= 20 DO
    SELECT ot.kapasite INTO v_kap FROM oda o JOIN oda_tipi ot ON ot.id = o.oda_tipi_id WHERE o.id = r;
    SET k = 0;
    WHILE k <= 9 DO
      SET v_acik = FALSE;
      IF k = 7 THEN
        IF r <= 4 THEN      SET v_giris = CURDATE();                    SET v_gece = 2; SET v_durum = 'ONAYLI';
        ELSEIF r <= 8 THEN  SET v_giris = CURDATE() - INTERVAL 3 DAY;   SET v_gece = 3; SET v_durum = 'ONAYLI'; SET v_acik = TRUE;
        ELSEIF r <= 14 THEN SET v_giris = CURDATE() - INTERVAL 1 DAY;   SET v_gece = 3; SET v_durum = 'ONAYLI'; SET v_acik = TRUE;
        ELSEIF r <= 17 THEN SET v_giris = CURDATE() + INTERVAL 3 DAY;   SET v_gece = 3; SET v_durum = 'ONAYLI';
        ELSEIF r = 18 THEN  SET v_giris = CURDATE() + INTERVAL 3 DAY;   SET v_gece = 2; SET v_durum = 'IPTAL';
        ELSE                SET v_giris = CURDATE() + INTERVAL 5 DAY;   SET v_gece = 2; SET v_durum = 'BEKLEMEDE';
        END IF;
      ELSE
        SET v_giris = CURDATE() + INTERVAL (ELT(k + 1, -100, -85, -70, -55, -40, -25, -12, 0, 10, 25) + (r % 3)) DAY;
        SET v_gece  = 2 + ((r + k) % 3);
        IF k <= 6 THEN
          SET v_durum = IF((r * 3 + k) % 11 = 0, 'IPTAL', 'TAMAMLANDI');
        ELSEIF k = 8 THEN
          SET v_durum = 'ONAYLI';
        ELSE
          SET v_durum = IF(r % 2 = 0, 'BEKLEMEDE', 'ONAYLI');
        END IF;
      END IF;

      INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum, olusturma_zamani)
      VALUES (((r - 1) * 10 + k) % 50 + 1, r, v_giris, v_giris + INTERVAL v_gece DAY,
              1 + ((r + k) % v_kap), v_durum,
              LEAST(TIMESTAMP(v_giris - INTERVAL (10 + (r + k) % 20) DAY, '12:00:00'), NOW() - INTERVAL 1 HOUR));
      SET v_rez = LAST_INSERT_ID();

      IF v_durum = 'TAMAMLANDI' OR v_acik THEN
        SET v_gz = TIMESTAMP(v_giris, '14:00:00') + INTERVAL ((r * 7) % 120) MINUTE;
        SET v_cz = IF(v_acik, NULL, TIMESTAMP(v_giris + INTERVAL v_gece DAY, '10:00:00') + INTERVAL ((k * 13) % 90) MINUTE);
        INSERT INTO konaklama (rezervasyon_id, giris_zamani, cikis_zamani, giris_personel_id, cikis_personel_id)
        VALUES (v_rez, v_gz, v_cz, 1 + (r % 2), IF(v_acik, NULL, 2 - (r % 2)));
        SET v_kon = LAST_INSERT_ID();

        IF (r + k) % 2 = 0 THEN
          INSERT INTO konaklama_hizmeti (konaklama_id, ek_hizmet_id, adet, birim_fiyat, tarih)
          SELECT v_kon, id, v_gece, birim_fiyat, v_gz + INTERVAL 18 HOUR FROM ek_hizmet WHERE hizmet_adi = 'Kahvaltı';
        END IF;
        IF (r + k) % 3 = 0 THEN
          INSERT INTO konaklama_hizmeti (konaklama_id, ek_hizmet_id, adet, birim_fiyat, tarih)
          SELECT v_kon, id, v_gece, birim_fiyat, v_gz + INTERVAL 2 HOUR FROM ek_hizmet WHERE hizmet_adi = 'Otopark';
        END IF;
        IF (r + k) % 5 = 0 THEN
          INSERT INTO konaklama_hizmeti (konaklama_id, ek_hizmet_id, adet, birim_fiyat, tarih)
          SELECT v_kon, id, 1, birim_fiyat, v_gz + INTERVAL 20 HOUR FROM ek_hizmet WHERE hizmet_adi = 'Spa';
        END IF;

        IF NOT v_acik THEN
          INSERT INTO odeme (konaklama_id, tutar, odeme_turu, odeme_zamani)
          SELECT v_kon,
                 fn_oda_ucreti(o.oda_tipi_id, v_giris, v_giris + INTERVAL v_gece DAY)
                   + COALESCE((SELECT SUM(adet * birim_fiyat) FROM konaklama_hizmeti WHERE konaklama_id = v_kon), 0),
                 IF(k % 2 = 0, 'KART', 'NAKIT'), v_cz
            FROM oda o WHERE o.id = r;
          INSERT INTO temizlik_kaydi (oda_id, personel_id, tarih, durum)
          VALUES (r, 3 + (k % 2), v_cz + INTERVAL 2 HOUR, 'TAMAMLANDI');
        END IF;
      END IF;
      SET k = k + 1;
    END WHILE;
    SET r = r + 1;
  END WHILE;
END$$
DELIMITER ;

CALL sp_seed_rezervasyon();
DROP PROCEDURE sp_seed_rezervasyon;

-- Güncel oda durumları: açık konaklamalı odalar trigger ile DOLU oldu. Diğerleri:
UPDATE oda SET durum = 'BOS' WHERE id NOT IN (SELECT r.oda_id FROM konaklama k JOIN rezervasyon r ON r.id = k.rezervasyon_id WHERE k.cikis_zamani IS NULL);
INSERT INTO temizlik_kaydi (oda_id, personel_id, tarih, durum) VALUES (18, 3, NOW() - INTERVAL 1 HOUR, 'BAKIM_GEREKLI'); -- oda 18 -> BAKIMDA
UPDATE oda SET durum = 'TEMIZLIKTE' WHERE id = 19;                                                                       -- temizlik demosu

-- Seed gürültüsünü loglardan temizle (demo sırasında yalnızca canlı işlemler görünsün)
TRUNCATE TABLE islem_log;
