SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS otel_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE otel_db;

CREATE TABLE oda_tipi (
  id            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  tip_adi       VARCHAR(30)   NOT NULL,
  kapasite      TINYINT UNSIGNED NOT NULL,
  aciklama      VARCHAR(500)  NULL,
  temel_fiyat   DECIMAL(10,2) NOT NULL,
  CONSTRAINT pk_oda_tipi PRIMARY KEY (id),
  CONSTRAINT uq_oda_tipi_tip_adi UNIQUE (tip_adi),
  CONSTRAINT ck_oda_tipi_kapasite CHECK (kapasite BETWEEN 1 AND 10),
  CONSTRAINT ck_oda_tipi_temel_fiyat CHECK (temel_fiyat > 0)
) ENGINE=InnoDB;

CREATE TABLE oda (
  id           INT UNSIGNED NOT NULL AUTO_INCREMENT,
  oda_no       VARCHAR(10)  NOT NULL,
  kat          TINYINT      NOT NULL,
  oda_tipi_id  INT UNSIGNED NOT NULL,
  durum        VARCHAR(12)  NOT NULL DEFAULT 'BOS',
  CONSTRAINT pk_oda PRIMARY KEY (id),
  CONSTRAINT uq_oda_oda_no UNIQUE (oda_no),
  CONSTRAINT fk_oda_oda_tipi FOREIGN KEY (oda_tipi_id) REFERENCES oda_tipi(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_oda_durum CHECK (durum IN ('BOS','DOLU','TEMIZLIKTE','BAKIMDA')),
  CONSTRAINT ck_oda_kat CHECK (kat BETWEEN -2 AND 50)
) ENGINE=InnoDB;

CREATE TABLE sezon_fiyati (
  id                INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  oda_tipi_id       INT UNSIGNED  NOT NULL,
  sezon_adi         VARCHAR(50)   NOT NULL,
  baslangic_tarihi  DATE          NOT NULL,
  bitis_tarihi      DATE          NOT NULL,
  gecelik_fiyat     DECIMAL(10,2) NOT NULL,
  CONSTRAINT pk_sezon_fiyati PRIMARY KEY (id),
  CONSTRAINT fk_sezon_fiyati_oda_tipi FOREIGN KEY (oda_tipi_id) REFERENCES oda_tipi(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_sezon_fiyati_tarih CHECK (bitis_tarihi >= baslangic_tarihi),
  CONSTRAINT ck_sezon_fiyati_fiyat CHECK (gecelik_fiyat > 0),
  INDEX idx_sezon_tip_tarih (oda_tipi_id, baslangic_tarihi, bitis_tarihi)
) ENGINE=InnoDB;

CREATE TABLE misafir (
  id            INT UNSIGNED NOT NULL AUTO_INCREMENT,
  ad            VARCHAR(50)  NOT NULL,
  soyad         VARCHAR(50)  NOT NULL,
  kimlik_turu   VARCHAR(8)   NOT NULL,
  kimlik_no     VARCHAR(20)  NOT NULL,
  telefon       VARCHAR(20)  NOT NULL,
  eposta        VARCHAR(120) NOT NULL,
  dogum_tarihi  DATE         NOT NULL,
  CONSTRAINT pk_misafir PRIMARY KEY (id),
  CONSTRAINT uq_misafir_kimlik UNIQUE (kimlik_turu, kimlik_no),
  CONSTRAINT uq_misafir_eposta UNIQUE (eposta),
  CONSTRAINT ck_misafir_kimlik_turu CHECK (kimlik_turu IN ('TC','PASAPORT')),
  CONSTRAINT ck_misafir_tc CHECK (kimlik_turu <> 'TC' OR REGEXP_LIKE(kimlik_no, '^[1-9][0-9]{10}$')),
  CONSTRAINT ck_misafir_eposta CHECK (eposta LIKE '%_@_%._%')
) ENGINE=InnoDB;

CREATE TABLE personel (
  id                INT UNSIGNED NOT NULL AUTO_INCREMENT,
  ad                VARCHAR(50)  NOT NULL,
  soyad             VARCHAR(50)  NOT NULL,
  gorev             VARCHAR(15)  NOT NULL,
  ise_giris_tarihi  DATE         NOT NULL,
  CONSTRAINT pk_personel PRIMARY KEY (id),
  CONSTRAINT ck_personel_gorev CHECK (gorev IN ('RESEPSIYON','KAT_GOREVLISI','YONETICI'))
) ENGINE=InnoDB;

CREATE TABLE kullanici (
  id                INT UNSIGNED NOT NULL AUTO_INCREMENT,
  kullanici_adi     VARCHAR(50)  NOT NULL,
  sifre_hash        CHAR(60)     NOT NULL,
  rol               VARCHAR(10)  NOT NULL,
  misafir_id        INT UNSIGNED NULL,
  personel_id       INT UNSIGNED NULL,
  olusturma_zamani  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_kullanici PRIMARY KEY (id),
  CONSTRAINT uq_kullanici_adi UNIQUE (kullanici_adi),
  CONSTRAINT uq_kullanici_misafir UNIQUE (misafir_id),
  CONSTRAINT uq_kullanici_personel UNIQUE (personel_id),
  CONSTRAINT fk_kullanici_misafir FOREIGN KEY (misafir_id) REFERENCES misafir(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_kullanici_personel FOREIGN KEY (personel_id) REFERENCES personel(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_kullanici_rol CHECK (rol IN ('MISAFIR','RESEPSIYON','YONETICI')),
  CONSTRAINT ck_kullanici_baglanti CHECK (
       (rol = 'MISAFIR' AND misafir_id IS NOT NULL AND personel_id IS NULL)
    OR (rol IN ('RESEPSIYON','YONETICI') AND personel_id IS NOT NULL AND misafir_id IS NULL))
) ENGINE=InnoDB;

CREATE TABLE rezervasyon (
  id                INT UNSIGNED NOT NULL AUTO_INCREMENT,
  misafir_id        INT UNSIGNED NOT NULL,
  oda_id            INT UNSIGNED NOT NULL,
  giris_tarihi      DATE         NOT NULL,
  cikis_tarihi      DATE         NOT NULL,
  kisi_sayisi       TINYINT UNSIGNED NOT NULL,
  durum             VARCHAR(12)  NOT NULL DEFAULT 'BEKLEMEDE',
  olusturma_zamani  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_rezervasyon PRIMARY KEY (id),
  CONSTRAINT fk_rezervasyon_misafir FOREIGN KEY (misafir_id) REFERENCES misafir(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_rezervasyon_oda FOREIGN KEY (oda_id) REFERENCES oda(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_rezervasyon_tarih CHECK (cikis_tarihi > giris_tarihi),
  CONSTRAINT ck_rezervasyon_sure CHECK (DATEDIFF(cikis_tarihi, giris_tarihi) <= 30),
  CONSTRAINT ck_rezervasyon_kisi CHECK (kisi_sayisi >= 1),
  CONSTRAINT ck_rezervasyon_durum CHECK (durum IN ('BEKLEMEDE','ONAYLI','IPTAL','TAMAMLANDI')),
  INDEX idx_rez_oda_tarih (oda_id, giris_tarihi, cikis_tarihi),
  INDEX idx_rez_giris (giris_tarihi),
  INDEX idx_rez_cikis (cikis_tarihi)
) ENGINE=InnoDB;

CREATE TABLE konaklama (
  id                 INT UNSIGNED NOT NULL AUTO_INCREMENT,
  rezervasyon_id     INT UNSIGNED NOT NULL,
  giris_zamani       DATETIME     NOT NULL,
  cikis_zamani       DATETIME     NULL,
  giris_personel_id  INT UNSIGNED NOT NULL,
  cikis_personel_id  INT UNSIGNED NULL,
  CONSTRAINT pk_konaklama PRIMARY KEY (id),
  CONSTRAINT uq_konaklama_rezervasyon UNIQUE (rezervasyon_id),
  CONSTRAINT fk_konaklama_rezervasyon FOREIGN KEY (rezervasyon_id) REFERENCES rezervasyon(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_konaklama_giris_personel FOREIGN KEY (giris_personel_id) REFERENCES personel(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_konaklama_cikis_personel FOREIGN KEY (cikis_personel_id) REFERENCES personel(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_konaklama_zaman CHECK (cikis_zamani IS NULL OR cikis_zamani > giris_zamani),
  CONSTRAINT ck_konaklama_cikis_personel CHECK ((cikis_zamani IS NULL) = (cikis_personel_id IS NULL))
) ENGINE=InnoDB;

CREATE TABLE ek_hizmet (
  id           INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  hizmet_adi   VARCHAR(50)   NOT NULL,
  birim_fiyat  DECIMAL(10,2) NOT NULL,
  CONSTRAINT pk_ek_hizmet PRIMARY KEY (id),
  CONSTRAINT uq_ek_hizmet_adi UNIQUE (hizmet_adi),
  CONSTRAINT ck_ek_hizmet_fiyat CHECK (birim_fiyat > 0)
) ENGINE=InnoDB;

CREATE TABLE konaklama_hizmeti (
  id            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  konaklama_id  INT UNSIGNED  NOT NULL,
  ek_hizmet_id  INT UNSIGNED  NOT NULL,
  adet          SMALLINT UNSIGNED NOT NULL,
  birim_fiyat   DECIMAL(10,2) NOT NULL,
  tarih         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_konaklama_hizmeti PRIMARY KEY (id),
  CONSTRAINT fk_kh_konaklama FOREIGN KEY (konaklama_id) REFERENCES konaklama(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_kh_ek_hizmet FOREIGN KEY (ek_hizmet_id) REFERENCES ek_hizmet(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_kh_adet CHECK (adet BETWEEN 1 AND 100),
  CONSTRAINT ck_kh_fiyat CHECK (birim_fiyat > 0)
) ENGINE=InnoDB;

CREATE TABLE odeme (
  id            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  konaklama_id  INT UNSIGNED  NOT NULL,
  tutar         DECIMAL(10,2) NOT NULL,
  odeme_turu    VARCHAR(5)    NOT NULL,
  odeme_zamani  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_odeme PRIMARY KEY (id),
  CONSTRAINT fk_odeme_konaklama FOREIGN KEY (konaklama_id) REFERENCES konaklama(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_odeme_tutar CHECK (tutar > 0),
  CONSTRAINT ck_odeme_turu CHECK (odeme_turu IN ('NAKIT','KART')),
  INDEX idx_odeme_zaman (odeme_zamani)
) ENGINE=InnoDB;

CREATE TABLE temizlik_kaydi (
  id           INT UNSIGNED NOT NULL AUTO_INCREMENT,
  oda_id       INT UNSIGNED NOT NULL,
  personel_id  INT UNSIGNED NOT NULL,
  tarih        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  durum        VARCHAR(14)  NOT NULL,
  CONSTRAINT pk_temizlik_kaydi PRIMARY KEY (id),
  CONSTRAINT fk_temizlik_oda FOREIGN KEY (oda_id) REFERENCES oda(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT fk_temizlik_personel FOREIGN KEY (personel_id) REFERENCES personel(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT ck_temizlik_durum CHECK (durum IN ('TAMAMLANDI','BAKIM_GEREKLI')),
  INDEX idx_temizlik_oda_tarih (oda_id, tarih)
) ENGINE=InnoDB;

CREATE TABLE islem_log (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  tablo_adi     VARCHAR(30)  NOT NULL,
  islem         VARCHAR(6)   NOT NULL,
  kayit_id      INT UNSIGNED NOT NULL,
  eski_deger    JSON         NULL,
  yeni_deger    JSON         NULL,
  db_kullanici  VARCHAR(100) NOT NULL,
  uygulama_kullanici VARCHAR(50) NULL,
  uygulama_rol      VARCHAR(20) NULL,
  islem_zamani  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT pk_islem_log PRIMARY KEY (id),
  CONSTRAINT ck_islem_log_islem CHECK (islem IN ('INSERT','UPDATE','DELETE')),
  INDEX idx_log_tablo_kayit (tablo_adi, kayit_id),
  INDEX idx_log_zaman (islem_zamani)
) ENGINE=InnoDB;
