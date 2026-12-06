SET NAMES utf8mb4;
-- 04_views.sql
USE otel_db;

-- V1: Bugün giriş ve çıkış yapacak misafirler
CREATE OR REPLACE VIEW v_bugun_giris_cikis AS
SELECT 'GIRIS'                  AS hareket,
       r.id                     AS rezervasyon_id,
       k.id                     AS konaklama_id,
       m.id                     AS misafir_id,
       CONCAT(m.ad, ' ', m.soyad) AS misafir_ad_soyad,
       m.telefon,
       o.id                     AS oda_id,
       o.oda_no,
       r.giris_tarihi,
       r.cikis_tarihi,
       r.kisi_sayisi,
       r.durum                  AS rezervasyon_durumu,
       IF(k.id IS NULL, 'BEKLIYOR', 'TAMAMLANDI') AS islem_durumu
  FROM rezervasyon r
  JOIN misafir m ON m.id = r.misafir_id
  JOIN oda o     ON o.id = r.oda_id
  LEFT JOIN konaklama k ON k.rezervasyon_id = r.id
 WHERE r.giris_tarihi = CURDATE()
   AND r.durum IN ('ONAYLI','TAMAMLANDI')
UNION ALL
SELECT 'CIKIS', r.id, k.id, m.id, CONCAT(m.ad, ' ', m.soyad), m.telefon, o.id, o.oda_no,
       r.giris_tarihi, r.cikis_tarihi, r.kisi_sayisi, r.durum,
       IF(k.cikis_zamani IS NULL, 'BEKLIYOR', 'TAMAMLANDI')
  FROM rezervasyon r
  JOIN misafir m   ON m.id = r.misafir_id
  JOIN oda o       ON o.id = r.oda_id
  JOIN konaklama k ON k.rezervasyon_id = r.id
 WHERE r.cikis_tarihi = CURDATE();

-- V2: Oda bazında güncel durum + son temizlik tarihi + içerideki misafir
CREATE OR REPLACE VIEW v_oda_durum AS
SELECT o.id            AS oda_id,
       o.oda_no,
       o.kat,
       ot.tip_adi,
       o.durum,
       (SELECT MAX(t.tarih) FROM temizlik_kaydi t
         WHERE t.oda_id = o.id AND t.durum = 'TAMAMLANDI') AS son_temizlik_tarihi,
       ak.konaklama_id  AS aktif_konaklama_id,
       ak.misafir_ad_soyad AS aktif_misafir,
       ak.cikis_tarihi  AS planlanan_cikis
  FROM oda o
  JOIN oda_tipi ot ON ot.id = o.oda_tipi_id
  LEFT JOIN (
        SELECT r.oda_id, k.id AS konaklama_id, CONCAT(m.ad, ' ', m.soyad) AS misafir_ad_soyad, r.cikis_tarihi
          FROM konaklama k
          JOIN rezervasyon r ON r.id = k.rezervasyon_id
          JOIN misafir m     ON m.id = r.misafir_id
         WHERE k.cikis_zamani IS NULL
       ) ak ON ak.oda_id = o.id;

-- V3: Rezervasyon detay listesi (misafir + resepsiyon ekranları)
CREATE OR REPLACE VIEW v_rezervasyon_detay AS
SELECT r.id AS rezervasyon_id,
       r.misafir_id,
       CONCAT(m.ad, ' ', m.soyad) AS misafir_ad_soyad,
       m.eposta AS misafir_eposta,
       r.oda_id,
       o.oda_no,
       ot.tip_adi,
       r.giris_tarihi,
       r.cikis_tarihi,
       DATEDIFF(r.cikis_tarihi, r.giris_tarihi) AS gece_sayisi,
       r.kisi_sayisi,
       r.durum,
       r.olusturma_zamani,
       fn_oda_ucreti(o.oda_tipi_id, r.giris_tarihi, r.cikis_tarihi) AS oda_tutari,
       k.id AS konaklama_id
  FROM rezervasyon r
  JOIN misafir m  ON m.id = r.misafir_id
  JOIN oda o      ON o.id = r.oda_id
  JOIN oda_tipi ot ON ot.id = o.oda_tipi_id
  LEFT JOIN konaklama k ON k.rezervasyon_id = r.id;

-- V4: Misafirin geçmiş (kapanmış) konaklamaları
CREATE OR REPLACE VIEW v_misafir_gecmis AS
SELECT r.misafir_id,
       k.id AS konaklama_id,
       r.id AS rezervasyon_id,
       o.oda_no,
       ot.tip_adi,
       r.giris_tarihi,
       r.cikis_tarihi,
       k.giris_zamani,
       k.cikis_zamani,
       fn_oda_ucreti(o.oda_tipi_id, r.giris_tarihi, r.cikis_tarihi) AS oda_tutari,
       COALESCE((SELECT SUM(kh.adet * kh.birim_fiyat) FROM konaklama_hizmeti kh WHERE kh.konaklama_id = k.id), 0) AS hizmet_tutari,
       COALESCE((SELECT SUM(od.tutar) FROM odeme od WHERE od.konaklama_id = k.id), 0) AS odenen_tutar
  FROM konaklama k
  JOIN rezervasyon r ON r.id = k.rezervasyon_id
  JOIN oda o         ON o.id = r.oda_id
  JOIN oda_tipi ot   ON ot.id = o.oda_tipi_id
 WHERE k.cikis_zamani IS NOT NULL;
