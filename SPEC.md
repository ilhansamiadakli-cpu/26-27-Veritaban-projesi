# SPEC.md — Otel Rezervasyon ve Konaklama Yönetim Sistemi
**Teknik Sözleşme v1.1** · Hedef: 100/100 + 10 ek puan · Süre: 14 gün · Ekip: İlhan (Backend & DB lideri), Sercan (Frontend & DB)

> **Bu belge Antigravity için bağlayıcıdır.** "ZORUNLU" yazan her madde aynen uygulanır; "YASAK" yazan her madde hiçbir koşulda yapılmaz. Bu belgede yazmayan bir karar gerekiyorsa ajan **durur ve sorar**, kendisi uydurmaz. Çalışma protokolü `SKILLS.md`, sıra ve tarih `ROADMAP_14_DAYS.md` içindedir.
>
> Bu belgedeki tüm SQL davranışları (şema, trigger, SP, view, transaction, seed, benchmark) MySQL **8.0.46** üzerinde derlenip test edilmiştir; §5'teki beklenen sayılar o testin gerçek çıktısıdır.

---

## 0. İçindekiler
1. Kapsam
2. Teknoloji yığını ve sürüm sabitleri
3. Depo (monorepo) yapısı
4. Çalışma ortamı (Yerel MySQL 8.0, Mailpit, saat dilimi, karakter seti, sıfırlama)
5. Veritabanı (adlandırma, DDL, 3NF kanıtı, indeksler, hata kataloğu, trigger/SP/view/transaction, eşzamanlılık, seed, testler, benchmark)
6. Backend (paket ağacı, erişim stratejisi, hata eşleme, güvenlik, REST API kataloğu, e-posta)
7. Frontend (sayfa ağacı, mock stratejisi, grafik ekranı)
8. Ek puan modülleri
9. Puan tablosu ↔ teslim eşlemesi
- Ek A–E: Doğrulanmış referans SQL (`02`–`05` ve benchmark script'i, MySQL 8.0.46'da test edildi)

---

## 1. Kapsam

**Kapsam içi:** Tek otel. PDF'teki 13 tablo + tüm zorunlu DB nesneleri + REST API + 3 rollü frontend + Postman koleksiyonu + rapor + video. Ek puan: (a) rezervasyon onayında e-posta, (b) aylık doluluk/gelir grafikleri.

**Kapsam dışı (YASAK):** çoklu otel, online ödeme entegrasyonu, refresh token, şifre sıfırlama, dosya yükleme, çoklu dil, erken çıkış indirimi, kısmi/peşin ödeme, rezervasyon tarih değişikliği ekranı (DB trigger'ı UPDATE'i yine de korur), mobil uygulama.

**Bilinçli iş kuralı kararları (kesin):**

| # | Kural | Karar |
|---|---|---|
| K1 | Tarih aralığı semantiği | `[giris_tarihi, cikis_tarihi)` yarı-açık. Çıkış günü başka bir rezervasyonun giriş günü olabilir. Gece sayısı = `DATEDIFF(cikis, giris)`. |
| K2 | Çakışma koşulu | `yeni_giris < mevcut_cikis AND yeni_cikis > mevcut_giris`, aynı oda, `durum <> 'IPTAL'`, UPDATE'te kendi satırı hariç. |
| K3 | Konaklama süresi | 1–30 gece (CHECK + SP). |
| K4 | Fiyat | Her gece için o gecenin tarihini kapsayan `sezon_fiyati.gecelik_fiyat`; yoksa `oda_tipi.temel_fiyat`. Sezonlar aynı oda tipi için çakışamaz (trigger). Bitiş tarihi **dahil**. |
| K5 | Ücretlendirme tarihi | Rezervasyon tarihleri (`giris_tarihi`..`cikis_tarihi`) baz alınır, gerçek giriş/çıkış saati değil. |
| K6 | Rezervasyon tutarı saklanmaz | Türetilmiş veri; her zaman `fn_oda_ucreti` ile hesaplanır (3NF). Gerçekleşen gelirin tek doğru kaynağı `odeme` tablosudur. |
| K7 | Ek hizmet fiyatı | `konaklama_hizmeti.birim_fiyat` eklendiği andaki fiyatın kopyasıdır (tarihsel kayıt, §5.4). Sunucu `ek_hizmet.birim_fiyat`'tan kopyalar; istemci fiyat göndermez. |
| K8 | Ödeme | Yalnızca check-out'ta, tek seferde, kalan borca **tam eşit** tutarla alınır. |
| K9 | Rezervasyon yaşam döngüsü | `BEKLEMEDE → ONAYLI → TAMAMLANDI`; `BEKLEMEDE/ONAYLI → IPTAL`. `IPTAL`'den çıkış yok (trigger). |
| K10 | Müsaitlik | Gelecek tarih aramasında `oda.durum` (anlık fiziksel durum) **kullanılmaz**; yalnızca rezervasyonlara bakılır. Tek istisna: `BAKIMDA` odalar listelenmez ve yeni rezervasyon alamaz. |
| K11 | Check-in koşulları | Rezervasyon `ONAYLI`, `giris_tarihi <= bugün < cikis_tarihi`, daha önce check-in yok, oda `BOS`. |
| K12 | Oda durum geçişleri | `BOS→DOLU` (check-in trigger), `DOLU→TEMIZLIKTE` (check-out trigger), `TEMIZLIKTE→BOS` veya `→BAKIMDA` (temizlik kaydı trigger), `BOS↔BAKIMDA` (yönetici, PATCH uç noktası). Başka yol YASAK. |
| K13 | Misafir rezervasyonu | Misafir yalnızca kendi adına rezervasyon yapar; `giris_tarihi >= bugün` (servis katmanı; CHECK içinde `CURDATE()` kullanılamaz). |
| K14 | Misafir iptali | Yalnızca kendi rezervasyonu, durum `BEKLEMEDE/ONAYLI`, `giris_tarihi > bugün`. Resepsiyon/yönetici: konaklaması başlamamış her `BEKLEMEDE/ONAYLI` rezervasyonu iptal edebilir. |
| K15 | Yaş | Misafir ≥ 18 yaş (servis katmanı; CHECK içinde `CURDATE()` kullanılamaz). |
| K16 | Giriş bilgisi | Login `kullanici_adi` + şifre ile yapılır (e-posta değil; bkz. §5.4 3NF gerekçesi). |
| K17 | Kat görevlisi | Sisteme giriş yapmaz. Temizlik kaydını resepsiyon/yönetici, kat görevlisini seçerek girer. |

---

## 2. Teknoloji yığını ve sürüm sabitleri

### 2.1 Backend
| Bileşen | Sürüm (sabit) | Not |
|---|---|---|
| Java | **21** (Temurin 21 LTS) | `maven.compiler.release=21` |
| Spring Boot | **3.5.16** | parent BOM; tüm Spring/Hibernate/Jackson sürümlerini BOM yönetir |
| Maven | 3.9.x + Maven Wrapper (`mvnw`) | Sistem Maven'ı YASAK, her komut `./mvnw` |
| Starter'lar | `web`, `data-jpa`, `jdbc`, `security`, `validation`, `mail`, `actuator` | |
| MySQL sürücüsü | `com.mysql:mysql-connector-j` (BOM sürümü) | `runtime` scope |
| JWT | `io.jsonwebtoken:jjwt-api/impl/jackson` **0.12.6** | HS256 |
| OpenAPI | `org.springdoc:springdoc-openapi-starter-webmvc-ui` **2.8.16** | `/swagger-ui.html` |
| Test | `spring-boot-starter-test`, `spring-security-test` | Entegrasyon testleri yerel `otel_db_test` şemasında koşar (Testcontainers YASAK) |
| Lombok | **YASAK** | DTO'lar Java `record`; entity'lerde açık getter/setter. (Ajan/IDE uyumsuzluklarını ve "sihirli" kodu önler; iki kişi de her satırı açıklayabilmeli.) |
| MapStruct | **YASAK** | Eşleme elle, `*Mapper` sınıflarında statik metotlarla |

### 2.2 Veritabanı ve araçlar
| Bileşen | Sürüm | Not |
|---|---|---|
| MySQL | **8.0** (Yerel kurulum, `mysql@8.0`; referans testi 8.0.46) | InnoDB, `utf8mb4_0900_ai_ci`, `default-time-zone=+03:00`, `log_bin_trust_function_creators=1` |
| Mail sunucusu | **Mailpit** (Yerel kurulum: `brew install mailpit`) | SMTP `1025`, Web UI `http://localhost:8025` (`mailpit` komutuyla başlar). Mailtrap yerine seçildi: hesap/kota gerektirmez, internetsiz çalışır, videoda gelen kutusu canlı gösterilir. |
| ER diyagramı | MySQL Workbench 8.0 → *Database › Reverse Engineer* | PNG: `docs/er-diyagrami.png` |
| API testi | Postman (koleksiyon v2.1) + Newman (`npx newman`) | `postman/` klasörü |

### 2.3 Frontend (sabitlenmiş seçim ve gerekçe)
**Seçim: React 18 + Vite 6 + TypeScript 5 + Tailwind CSS 3 + TanStack Query 5 + Recharts 2 + MSW 2.**
Gerekçe: (1) Vite sıfır-konfigürasyonla saniyeler içinde açılır; (2) Tailwind ile ayrı CSS dosyası ve bileşen kütüphanesi öğrenmeden sade ekran üretilir; (3) TypeScript tipleri §6.6 sözleşmesinin birebir kopyasıdır, böylece backend'le uyumsuzluk derleme anında yakalanır; (4) TanStack Query yükleniyor/hata/yeniden-çekme kodunu ortadan kaldırır; (5) Recharts deklaratif JSX ile 20 satırda grafik çizer; (6) MSW, gerçek backend olmadan **aynı axios çağrılarına** sahte yanıt döner, böylece Sercan 1. günden itibaren bağımsız çalışır. Major sürümler bilinçli olarak bir önceki kararlı hatta (React 18, Vite 6, Tailwind 3, Recharts 2, Router 6) sabitlendi: yapay zekâ ajanlarının ve örnek kaynakların en olgun olduğu sürümler bunlar; 2 haftalık projede yeni major sürüm riski alınmaz.

| Paket | Sürüm (package.json'a **tam** yazılır, `^`/`~` YASAK) |
|---|---|
| react, react-dom | 18.3.1 |
| @types/react, @types/react-dom | 18.3.x'in son yaması (kurulumda `npm i -D @types/react@18 @types/react-dom@18` ile çözülen sürüm sabitlenir) |
| vite | 6.4.6 |
| @vitejs/plugin-react | 4.7.0 |
| typescript | 5.9.3 |
| tailwindcss | 3.4.19 |
| postcss | 8.5.34 |
| autoprefixer | 10.7.1 |
| react-router-dom | 6.30.6 |
| @tanstack/react-query | 5.108.4 |
| axios | 1.22.0 |
| recharts | 2.15.4 |
| react-hot-toast | 2.6.1 |
| msw | 2.15.0 (devDependency) |

Bileşen kütüphanesi (MUI, shadcn, Ant vb.) **YASAK**. Tarih kütüphanesi (dayjs, moment) **YASAK**: tarihler `YYYY-MM-DD` string'i olarak `<input type="date">` ile taşınır.

---

## 3. Depo (monorepo) yapısı

```
26-27-veritaban-projesi/
├── odev1/                            # DOKUNULMAZ (önceki ders ödevi, salt okunur)
├── SPEC.md  SKILLS.md  ROADMAP_14_DAYS.md  README.md
├── .gitignore  .editorconfig
├── database/
│   ├── reset_db.sh                   # Tek komutla sıfırlama (otel_db / otel_db_test)
│   ├── 01_schema.sql                 # İlhan
│   ├── 02_functions_procedures.sql   # İlhan
│   ├── 03_triggers.sql               # İlhan
│   ├── 04_views.sql                  # Sercan
│   ├── 05_seed.sql                   # Sercan
│   ├── tests/                        # Sercan (İlhan inceler)
│   │   ├── 10_schema_test.sql
│   │   ├── 20_trigger_test.sql
│   │   ├── 30_procedure_view_test.sql
│   │   ├── 40_checkout_tx_test.sql
│   │   └── 50_concurrency_test.md    # iki terminalli elle test adımları
│   ├── demo/
│   │   └── video_rollback_demo.sql   # videoda çalıştırılacak script
│   └── bench/
│       └── 99_index_benchmark.sql    # otel_db'ye dokunmaz, ayrı şema
├── backend/                          # İlhan
│   ├── mvnw  mvnw.cmd  pom.xml
│   └── src/main/java/com/otel/... (bkz. §6.1)
├── frontend/                         # Sercan
│   └── (bkz. §7.1)
├── postman/
│   ├── Otel.postman_collection.json
│   └── Otel.local.postman_environment.json
└── docs/
    ├── er-diyagrami.png
    ├── benchmark-sonuclari.md
    ├── rapor/RAPOR.md  (→ RAPOR.pdf)
    └── video-senaryosu.md
```

`database/` altındaki 01–05 dosyaları `database/reset_db.sh` tarafından **alfabetik sırayla** çalıştırılır. Sıra değiştirilemez: fonksiyonlar (02) trigger'lardan (03) önce, view'lar (04) fonksiyonlardan sonra, seed (05) her şeyden sonra gelir. `tests/`, `demo/`, `bench/` alt klasörleri sıfırlama betiği tarafından çalıştırılmaz (yalnızca 01–05 dosyaları yüklenir).

---

## 4. Çalışma ortamı (Yerel MySQL 8.0 + Mailpit, Docker YASAK)

### 4.1 Yerel MySQL 8.0 ve Mailpit kurulumu (ZORUNLU, tek seferlik)
1. **MySQL yapılandırması (`my.cnf`):** `[mysqld]` bloğuna aşağıdaki satırlar eklenir ve servis yeniden başlatılır (`brew services restart mysql`):
   ```ini
   [mysqld]
   character-set-server = utf8mb4
   collation-server = utf8mb4_0900_ai_ci
   default-time-zone = '+03:00'
   log_bin_trust_function_creators = 1
   ```
2. **Uygulama kullanıcısı ve test şeması yetkisi (tek seferlik, root ile):**
   ```sql
   CREATE USER IF NOT EXISTS 'otel_app'@'localhost' IDENTIFIED BY 'otel_app123';
   GRANT ALL PRIVILEGES ON otel_db.* TO 'otel_app'@'localhost';
   GRANT ALL PRIVILEGES ON otel_db_test.* TO 'otel_app'@'localhost';
   FLUSH PRIVILEGES;
   ```
3. **Mailpit:** `brew install mailpit` ile kurulur; geliştirme ve video sırasında ayrı bir terminalde `mailpit` komutuyla çalıştırılır (SMTP `1025`, Web UI `http://localhost:8025`). Port `3306` değiştirilmez (Postman/README tutarlılığı).

### 4.2 Veritabanını sıfırlama (tek yol)
```bash
./database/reset_db.sh otel_db
# hazır olduğunu doğrula:
mysql -uotel_app -potel_app123 otel_db -e "SELECT COUNT(*) FROM rezervasyon"   # 200
```
SQL dosyası değiştiğinde **tek** doğru yöntem budur. Spring `spring.sql.init` ve Hibernate `ddl-auto=create/update` **YASAK** (ikisi de `DELIMITER` içeren script'leri çalıştıramaz ve trigger/SP'leri bilmez).

> ⚠️ **Tarih tuzağı:** Seed tarihleri yükleme gününe göre (`CURDATE()`) üretilir. "Bugün giriş/çıkış" listesinin dolu olması için **video çekiminden hemen önce** veritabanı yeniden oluşturulur.

### 4.3 Saat dilimi ve karakter seti
- MySQL oturum saati `+03:00` (`my.cnf`). Uygulama `main()` içinde `TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul"))` çağırır; böylece Java'daki `LocalDate.now()` ile MySQL `CURDATE()` aynı günü verir.
- JDBC URL'de `connectionTimeZone=SERVER` kullanılır. `forceConnectionTimeZoneToSession=true` + `Europe/Istanbul` **YASAK**: bazı MySQL kurulumlarında zaman dilimi tabloları yüklü değildir, bağlantı "Unknown or incorrect time zone" hatasıyla düşer.
- Tüm zaman sütunları `DATETIME` (TIMESTAMP değil); Java tarafı `LocalDate` / `LocalDateTime`. `Instant`, `ZonedDateTime`, `java.util.Date` **YASAK**.
- Her `.sql` dosyasının ilk satırı `SET NAMES utf8mb4;` olur.
- Collation `utf8mb4_turkish_ci` **YASAK**: Türkçe collation'da `'I'` ile `'i'` eşit değildir; e-posta/kullanıcı adı benzersizliği bozulur. Kullanıcı adı ve e-posta servis katmanında `toLowerCase(Locale.ROOT)` ile normalize edilir.

---

## 5. Veritabanı

### 5.1 Adlandırma kuralları
- Tablo ve sütun adları **küçük harf + snake_case + ASCII**. Gerekçe: Windows'ta `lower_case_table_names=1`, Linux'ta `0`; `OdaTipi` gibi büyük harfli adlar Windows'ta `odatipi` olur ve Linux'taki Hibernate eşlemesi kırılır. Spring Boot'un varsayılan `CamelCaseToUnderscoresNamingStrategy`'si `odaTipi` alanını `oda_tipi` sütununa zaten eşler.
- Kısıt adları: `pk_<tablo>`, `fk_<tablo>_<hedef>`, `uq_<tablo>_<sütun>`, `ck_<tablo>_<kural>`, indeks `idx_<kısa>_<sütunlar>`.
- Nesneler: fonksiyon `fn_`, prosedür `sp_`, view `v_`, trigger `trg_<tablo>_<b|a><i|u|d>` (ör. `trg_rezervasyon_bi` = BEFORE INSERT).

**PDF tablo adı ↔ fiziksel tablo eşlemesi** (raporda bu tablo yer alır):

| PDF | Fiziksel | | PDF | Fiziksel |
|---|---|---|---|---|
| OdaTipi | `oda_tipi` | | Konaklama | `konaklama` |
| Oda | `oda` | | EkHizmet | `ek_hizmet` |
| SezonFiyati | `sezon_fiyati` | | KonaklamaHizmeti | `konaklama_hizmeti` |
| Misafir | `misafir` | | Odeme | `odeme` |
| Kullanici | `kullanici` | | TemizlikKaydi | `temizlik_kaydi` |
| Personel | `personel` | | IslemLog | `islem_log` |
| Rezervasyon | `rezervasyon` | | | |

### 5.2 Enum değerleri (DB = Java enum sabiti = JSON değeri, birebir)
`MySQL ENUM` tipi **YASAK** → `VARCHAR + CHECK` kullanılır (standart SQL, Hibernate şema uyumu sorunsuz). Değerler BÜYÜK HARF ASCII'dir; Java'da `@Enumerated(EnumType.STRING)` dönüşümsüz çalışır.

| Alan | Değerler | Java enum |
|---|---|---|
| `oda.durum` | `BOS`, `DOLU`, `TEMIZLIKTE`, `BAKIMDA` | `OdaDurum` |
| `rezervasyon.durum` | `BEKLEMEDE`, `ONAYLI`, `IPTAL`, `TAMAMLANDI` | `RezervasyonDurum` |
| `kullanici.rol` | `MISAFIR`, `RESEPSIYON`, `YONETICI` | `Rol` |
| `personel.gorev` | `RESEPSIYON`, `KAT_GOREVLISI`, `YONETICI` | `Gorev` |
| `odeme.odeme_turu` | `NAKIT`, `KART` | `OdemeTuru` |
| `temizlik_kaydi.durum` | `TAMAMLANDI`, `BAKIM_GEREKLI` | `TemizlikDurum` |
| `misafir.kimlik_turu` | `TC`, `PASAPORT` | `KimlikTuru` |
| `islem_log.islem` | `INSERT`, `UPDATE`, `DELETE` | (String) |

Frontend'de kullanıcıya gösterilen Türkçe etiketler (`BOS → "Boş"`, `BAKIMDA → "Bakımda"`…) yalnızca `frontend/src/lib/labels.ts` içindeki tek bir sözlükten gelir.

### 5.3 Tam şema — `database/01_schema.sql` (ZORUNLU, aynen)

```sql
SET NAMES utf8mb4;
-- 01_schema.sql — otel_db şeması (MySQL 8.0, InnoDB, utf8mb4)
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
  islem_zamani  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT pk_islem_log PRIMARY KEY (id),
  CONSTRAINT ck_islem_log_islem CHECK (islem IN ('INSERT','UPDATE','DELETE')),
  INDEX idx_log_tablo_kayit (tablo_adi, kayit_id),
  INDEX idx_log_zaman (islem_zamani)
) ENGINE=InnoDB;
```

**Şemanın gizli tuzak çözümleri:**
- `kullanici.misafir_id` / `personel_id` FK'leri `ON DELETE RESTRICT`'tir. `SET NULL` veya `CASCADE` **YASAK**: MySQL, referential action'ı olan FK sütununun CHECK kısıtında (`ck_kullanici_baglanti`) kullanılmasına izin vermez (hata 3823).
- `CHECK` içinde `CURDATE()`/`NOW()` kullanılamaz (deterministik değil) → yaş (K15) ve "geçmişe rezervasyon" (K13) kuralları servis katmanındadır. `DATEDIFF` ve `REGEXP_LIKE` deterministiktir, CHECK'te kullanılabilir.
- `islem_log` dahil **tüm** tablolar InnoDB'dir. MyISAM bir log tablosu ROLLBACK'e katılmaz ve başarısız check-out'tan "hayalet" log satırları bırakırdı.
- `konaklama.cikis_zamani IS NULL` ⇔ konaklama açık. Ayrı bir "durum" sütunu yoktur (türetilmiş veri).

### 5.4 Normalizasyon (3NF) kanıtı
Her tabloda tek sütunlu yapay PK (`id`) vardır; bileşik anahtar olmadığından **kısmi bağımlılık (2NF ihlali) imkânsızdır**. Tüm sütunlar atomiktir; çok değerli alan yoktur (**1NF**). Aşağıda her tablonun fonksiyonel bağımlılıkları ve geçişli bağımlılık (3NF) kontrolü verilmiştir. Rapora bu tablo aynen girer.

| Tablo | Aday anahtarlar | Fonksiyonel bağımlılıklar | 3NF kontrolü |
|---|---|---|---|
| oda_tipi | `id`, `tip_adi` | id → tip_adi, kapasite, aciklama, temel_fiyat | Anahtar dışı sütunlar birbirini belirlemez ✔ |
| oda | `id`, `oda_no` | id → oda_no, kat, oda_tipi_id, durum | Kapasite/fiyat `oda`da **tutulmaz** (oda_tipi_id → kapasite geçişli bağımlılık olurdu) ✔ |
| sezon_fiyati | `id` | id → oda_tipi_id, sezon_adi, baslangic, bitis, gecelik_fiyat | ✔ |
| misafir | `id`, `(kimlik_turu, kimlik_no)`, `eposta` | id → ad, soyad, kimlik…, telefon, eposta, dogum_tarihi | Yaş saklanmaz (dogum_tarihi'nden türetilir) ✔ |
| personel | `id` | id → ad, soyad, gorev, ise_giris_tarihi | ✔ |
| kullanici | `id`, `kullanici_adi`, `misafir_id`, `personel_id` | id → kullanici_adi, sifre_hash, rol, misafir_id, personel_id | Ad/soyad/e-posta **tekrarlanmaz**, ilişkili misafir/personel kaydından okunur. Login için ayrı `kullanici_adi` seçilmesinin sebebi: `misafir.eposta`'yı `kullanici`ya kopyalamak aynı bilginin iki yerde tutulması olurdu. `rol`, `personel.gorev`'den türetilmez: bir YONETICI personele yalnızca RESEPSIYON yetkisi verilebilir, KAT_GOREVLISI'nin hesabı yoktur → `gorev → rol` bağımlılığı yoktur ✔ |
| rezervasyon | `id` | id → misafir_id, oda_id, giris, cikis, kisi_sayisi, durum, olusturma_zamani | Toplam tutar **saklanmaz** (K6) ✔ |
| konaklama | `id`, `rezervasyon_id` | id → rezervasyon_id, giris/cikis zamanı, personeller | Oda/misafir tekrarlanmaz, rezervasyondan JOIN ile gelir ✔ |
| ek_hizmet | `id`, `hizmet_adi` | id → hizmet_adi, birim_fiyat | ✔ |
| konaklama_hizmeti | `id` | id → konaklama_id, ek_hizmet_id, adet, birim_fiyat, tarih | `birim_fiyat` **ek_hizmet_id'ye fonksiyonel bağımlı değildir**: aynı hizmet farklı zamanlarda farklı fiyattan satılmış olabilir; satır, satış anındaki fiyatın tarihsel kaydıdır (fatura satırı ilkesi). Aksi halde yönetici fiyat değiştirdiğinde açık konaklamaların borcu geriye dönük değişirdi ✔ |
| odeme | `id` | id → konaklama_id, tutar, odeme_turu, odeme_zamani | ✔ |
| temizlik_kaydi | `id` | id → oda_id, personel_id, tarih, durum | ✔ |
| islem_log | `id` | id → tablo_adi, islem, kayit_id, eski/yeni JSON, db_kullanici, zaman | Denetim (audit) tablosu; JSON sütunları tek bir olayın anlık görüntüsüdür, sorgu ilişkisi kurulmaz ✔ |

### 5.5 İndeks listesi

| İndeks | Tablo(sütunlar) | Neden (hangi sorgu) |
|---|---|---|
| `uq_oda_oda_no` | oda(oda_no) | PDF: oda numarası araması; benzersizlik |
| `uq_misafir_eposta` | misafir(eposta) | PDF: misafir e-postası araması; benzersizlik |
| `idx_rez_oda_tarih` | rezervasyon(oda_id, giris_tarihi, cikis_tarihi) | Çakışma trigger'ı ve `sp_bos_odalar`'daki `NOT EXISTS` (PDF: rezervasyon tarihleri). Aynı zamanda `fk_rezervasyon_oda`'nın indeksidir. |
| `idx_rez_giris` | rezervasyon(giris_tarihi) | `v_bugun_giris_cikis` (giriş kolu), `sp_aylik_rapor` |
| `idx_rez_cikis` | rezervasyon(cikis_tarihi) | `v_bugun_giris_cikis` (çıkış kolu) |
| `idx_sezon_tip_tarih` | sezon_fiyati(oda_tipi_id, baslangic, bitis) | `fn_oda_ucreti` gece başına arama |
| `idx_odeme_zaman` | odeme(odeme_zamani) | `sp_aylik_rapor` gelir |
| `idx_temizlik_oda_tarih` | temizlik_kaydi(oda_id, tarih) | `v_oda_durum` son temizlik |
| `idx_log_tablo_kayit`, `idx_log_zaman` | islem_log | yönetici log ekranı |
| Unique'ler | oda_tipi.tip_adi, kullanici.kullanici_adi, kullanici.misafir_id, kullanici.personel_id, konaklama.rezervasyon_id, ek_hizmet.hizmet_adi, misafir(kimlik_turu,kimlik_no) | iş kuralı benzersizlikleri |

FK sütunlarının indeksleri InnoDB tarafından otomatik oluşturulur; ayrıca tanımlanmaz.

### 5.6 Hata kodu kataloğu (tek doğru kaynak)
Tüm iş kuralı hataları `SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = <kod>, MESSAGE_TEXT = '<ERR_KOD>: <ascii detay>'` ile fırlatılır. Java tarafı **eşlemeyi `MYSQL_ERRNO`'ya göre yapar** (`SQLException.getErrorCode()`), mesaj metnine göre değil. MESSAGE_TEXT ASCII'dir (karakter seti sorunu olmasın); kullanıcıya gösterilen Türkçe metin `ErrorCode` enum'undan gelir.

| errno | Kod | HTTP | Kullanıcı mesajı (ErrorCode enum) | Kaynak |
|---|---|---|---|---|
| 50001 | ERR_CAKISMA | 409 | Seçilen oda bu tarihlerde dolu. | sp_rezervasyon_kontrol |
| 50002 | ERR_GECERSIZ_TARIH | 400 | Çıkış tarihi giriş tarihinden sonra olmalıdır. | fn_oda_ucreti, sp_bos_odalar |
| 50003 | ERR_KAPASITE_ASIMI | 400 | Kişi sayısı oda kapasitesini aşıyor. | sp_rezervasyon_kontrol |
| 50004 | ERR_ODA_BULUNAMADI | 404 | Oda bulunamadı. | sp_rezervasyon_kontrol |
| 50005 | ERR_ODA_BAKIMDA | 409 | Bakımdaki odaya rezervasyon yapılamaz. | sp_rezervasyon_kontrol |
| 50006 | ERR_SURE_ASIMI | 400 | Konaklama en fazla 30 gece olabilir. | sp_bos_odalar |
| 50007 | ERR_GECERSIZ_YIL | 400 | Yıl 2000–2100 arasında olmalıdır. | sp_aylik_rapor |
| 50008 | ERR_IPTAL_GERI_ALINAMAZ | 409 | İptal edilmiş rezervasyon yeniden açılamaz. | trg_rezervasyon_bu |
| 50010 | ERR_SEZON_CAKISMA | 409 | Bu oda tipi için tarih aralığı başka bir sezonla çakışıyor. | trg_sezon_fiyati_bi/bu |
| 50020 | ERR_KONAKLAMA_KAPALI | 409 | Kapanmış konaklamaya hizmet eklenemez. | trg_konaklama_hizmeti_bi |
| 50030 | ERR_REZERVASYON_BULUNAMADI | 404 | Rezervasyon bulunamadı. | sp_checkin |
| 50031 | ERR_REZERVASYON_ONAYSIZ | 409 | Yalnızca onaylı rezervasyona giriş yapılabilir. | sp_checkin |
| 50032 | ERR_CHECKIN_TARIHI | 409 | Bugün bu rezervasyonun tarih aralığında değil. | sp_checkin |
| 50033 | ERR_ZATEN_CHECKIN | 409 | Bu rezervasyon için giriş zaten yapılmış. | sp_checkin |
| 50034 | ERR_ODA_HAZIR_DEGIL | 409 | Oda henüz hazır değil (boş durumda değil). | sp_checkin |
| 50040 | ERR_KONAKLAMA_BULUNAMADI | 404 | Konaklama bulunamadı. | sp_konaklama_tutar, sp_checkout |
| 50041 | ERR_ZATEN_CHECKOUT | 409 | Bu konaklama için çıkış zaten yapılmış. | sp_checkout |
| 50042 | ERR_ODEME_TUTARI | 409 | Ödeme tutarı kalan borca eşit değil. | sp_checkout |

Diğer MySQL hataları: `1062` → 409 `ERR_TEKRAR_KAYIT`; `1451` → 409 `ERR_KAYIT_KULLANIMDA` ("Bu kayıt başka kayıtlarda kullanıldığı için silinemez."); `1452` → 400 `ERR_GECERSIZ_REFERANS`; `3819` (CHECK) → 400 `ERR_KISIT_IHLALI`; `1406` → 400 `ERR_DEGER_COK_UZUN`.

### 5.7 Fonksiyon, prosedür, trigger ve view sözleşmeleri

Genel kurallar:
- Her SP/fonksiyon/trigger gövdesi `DELIMITER $$ ... $$ DELIMITER ;` içinde yazılır.
- Fonksiyonlar `READS SQL DATA` ile bildirilir (binlog açıkken zorunlu, aksi halde hata 1418).
- **Hiçbir trigger kendi tablosuna INSERT/UPDATE/DELETE yapmaz** (hata 1442'nin tek nedeni budur). Kendi satırını değiştirmek gerekiyorsa yalnızca `BEFORE` trigger'da `SET NEW.sutun = ...` kullanılır. Kendi tablosundan `SELECT` serbesttir.
- Trigger'lar ve trigger'ların çağırdığı prosedürler `START TRANSACTION/COMMIT/ROLLBACK` **içeremez** ve result set döndüremez.
- Trigger'larda kullanıcı bilgisi `USER()` ile alınır; `CURRENT_USER()` **YASAK** (trigger içinde DEFINER'ı döndürür).

#### 5.7.1 `fn_oda_ucreti` — gece bazlı fiyat algoritması (Tuzak #3)
```
fn_oda_ucreti(p_oda_tipi_id INT UNSIGNED, p_giris DATE, p_cikis DATE) RETURNS DECIMAL(10,2) READS SQL DATA
```
Davranış: `p_cikis <= p_giris` veya NULL → `50002`. `[p_giris, p_cikis)` aralığındaki her gece için recursive CTE ile bir satır üretilir; her gece için o tarihi kapsayan sezon fiyatı (`gece BETWEEN baslangic AND bitis`) alınır, yoksa `temel_fiyat` (COALESCE fallback). İki sezona yayılan rezervasyon kendiliğinden doğru hesaplanır çünkü hesap gece gecedir. ZORUNLU çekirdek:
```sql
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
```
Doğrulanmış örnekler (seed fiyatlarıyla, Standart temel 1500, Yaz 2250, Yılbaşı 3000):
- 28 Ara → 8 Oca (11 gece; yılbaşı sezonu 20.12–05.01 dahil): 9×3000 + 2×1500 = **30000.00**
- 1–4 Mart 2030 (sezon yok): 3×1500 = **4500.00** (fallback)
- 27–30 Ağustos (tamamı Yaz): 3×2250 = **6750.00**

#### 5.7.2 `sp_rezervasyon_kontrol` — çakışma çekirdeği (Tuzak #2)
```
sp_rezervasyon_kontrol(IN p_rezervasyon_id INT UNSIGNED /*INSERT'te NULL*/, IN p_oda_id INT UNSIGNED,
                       IN p_giris DATE, IN p_cikis DATE, IN p_kisi TINYINT UNSIGNED, IN p_yeni_kayit BOOLEAN)
```
Yalnızca trigger'lardan çağrılır (API'ye açılmaz; INSERT ve UPDATE trigger'ları aynı kodu kullanır, kopya kural yazılmaz). Sıra ZORUNLU:
1. `SELECT ot.kapasite, o.durum ... FROM oda o JOIN oda_tipi ot ... WHERE o.id = p_oda_id FOR UPDATE;` — **Oda satırı kilitlenir.** Aynı odaya eşzamanlı iki rezervasyon sıraya girer (yarış koşulu önlemi, §5.9). Oda yoksa `50004`.
2. `p_kisi > kapasite` → `50003`.
3. `p_yeni_kayit AND durum = 'BAKIMDA'` → `50005`.
4. Çakışma sorgusu **kilitli okuma** ile:
```sql
SELECT r.id INTO v_cakisan
  FROM rezervasyon r
 WHERE r.oda_id = p_oda_id
   AND r.durum <> 'IPTAL'
   AND (p_rezervasyon_id IS NULL OR r.id <> p_rezervasyon_id)
   AND p_giris < r.cikis_tarihi
   AND p_cikis > r.giris_tarihi
 LIMIT 1
 FOR SHARE;
```
   Bulunursa `50001`, mesaj `ERR_CAKISMA: oda bu tarihlerde dolu (cakisan rezervasyon #<id>)`.

#### 5.7.3 Trigger'lar (PDF 3 ister, sistem 14 trigger içerir)

| # | Trigger | Zaman/Olay | Davranış | PDF maddesi |
|---|---|---|---|---|
| T1a | `trg_rezervasyon_bi` | BEFORE INSERT rezervasyon | `NEW.durum <> 'IPTAL'` ise `CALL sp_rezervasyon_kontrol(NULL, NEW.oda_id, NEW.giris_tarihi, NEW.cikis_tarihi, NEW.kisi_sayisi, TRUE)` | (1) çakışma |
| T1b | `trg_rezervasyon_bu` | BEFORE UPDATE rezervasyon | (i) `OLD.durum='IPTAL' AND NEW.durum<>'IPTAL'` → `50008`. (ii) `NEW.durum<>'IPTAL'` **ve** oda_id/giris/cikis/kisi_sayisi'ndan biri değiştiyse `CALL sp_rezervasyon_kontrol(NEW.id, …, FALSE)`. Yalnızca durum değişikliği (ör. ONAYLI→TAMAMLANDI) kontrolü tetiklemez. | (1) çakışma, UPDATE |
| T2a | `trg_konaklama_ai` | AFTER INSERT konaklama | `NEW.cikis_zamani IS NULL` ise `UPDATE oda o JOIN rezervasyon r ON r.oda_id=o.id SET o.durum='DOLU' WHERE r.id=NEW.rezervasyon_id`. (Kapalı olarak eklenen tarihsel seed satırları odayı değiştirmez.) | (2) check-in → dolu |
| T2b | `trg_konaklama_au` | AFTER UPDATE konaklama | `OLD.cikis_zamani IS NULL AND NEW.cikis_zamani IS NOT NULL` ise aynı JOIN ile `o.durum='TEMIZLIKTE'` | (2) check-out → temizlikte |
| T2c | `trg_temizlik_ai` | AFTER INSERT temizlik_kaydi | `UPDATE oda SET durum = IF(NEW.durum='TAMAMLANDI','BOS','BAKIMDA') WHERE id=NEW.oda_id AND durum<>'DOLU'` | oda yaşam döngüsü |
| T3a–c | `trg_rezervasyon_ai/au/ad` | AFTER INSERT/UPDATE/DELETE rezervasyon | `islem_log`'a satır: `tablo_adi='rezervasyon'`, `islem`, `kayit_id`, `eski_deger`=`JSON_OBJECT(OLD...)` (INSERT'te NULL), `yeni_deger`=`JSON_OBJECT(NEW...)` (DELETE'te NULL), `db_kullanici=USER()` | (3) log |
| T3d–f | `trg_odeme_ai/au/ad` | AFTER INSERT/UPDATE/DELETE odeme | aynı kalıp, `tablo_adi='odeme'` | (3) log |
| T4a–b | `trg_sezon_fiyati_bi/bu` | BEFORE INSERT/UPDATE sezon_fiyati | Aynı oda tipinde `NEW.baslangic <= s.bitis AND NEW.bitis >= s.baslangic` (UPDATE'te `s.id<>NEW.id`) varsa `50010` (kapalı aralık; bitiş dahil) | fiyat belirsizliğini önler |
| T5 | `trg_konaklama_hizmeti_bi` | BEFORE INSERT konaklama_hizmeti | Konaklamanın `cikis_zamani` doluysa ve `NEW.tarih >= cikis_zamani` → `50020` | ek hizmet bütünlüğü |

JSON alanları: rezervasyon INSERT `{misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum}`; UPDATE eski/yeni `{oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum}`; DELETE eski `{misafir_id, oda_id, giris_tarihi, cikis_tarihi, durum}`. Ödeme INSERT `{konaklama_id, tutar, odeme_turu, odeme_zamani}`; UPDATE eski/yeni `{tutar, odeme_turu}`; DELETE eski `{konaklama_id, tutar, odeme_turu}`.

#### 5.7.4 Stored procedure'ler

| SP | İmza | Dönüş | Hata |
|---|---|---|---|
| **SP-1** `sp_bos_odalar` | `(IN p_giris DATE, IN p_cikis DATE, IN p_oda_tipi_id INT UNSIGNED /*NULL=hepsi*/, IN p_kisi TINYINT UNSIGNED /*NULL=1*/)` | Result set: `oda_id, oda_no, kat, oda_tipi_id, tip_adi, kapasite, gece_sayisi, toplam_tutar` — `ORDER BY toplam_tutar, oda_no` | 50002, 50006 |
| **SP-2** `sp_konaklama_tutar` | `(IN p_konaklama_id INT UNSIGNED, OUT p_oda_tutari DECIMAL(10,2), OUT p_hizmet_tutari DECIMAL(10,2), OUT p_toplam DECIMAL(10,2), OUT p_odenen DECIMAL(10,2))` | **Yalnızca OUT parametre**, result set YASAK (sp_checkout içinden çağrılır; result set dönerse istemciye fazladan sonuç kümesi sızar) | 50040 |
| **SP-3** `sp_aylik_rapor` | `(IN p_yil SMALLINT UNSIGNED)` | 12 satırlık result set: `ay, gun_sayisi, kapasite_gece, dolu_gece, doluluk_orani, odeme_adedi, gelir` | 50007 |
| `sp_checkin` | `(IN p_rezervasyon_id INT UNSIGNED, IN p_personel_id INT UNSIGNED, OUT p_konaklama_id INT UNSIGNED)` | OUT | 50030–50034 |
| `sp_checkout` | `(IN p_konaklama_id INT UNSIGNED, IN p_personel_id INT UNSIGNED, IN p_tutar DECIMAL(10,2), IN p_odeme_turu VARCHAR(5), OUT p_odeme_id INT UNSIGNED)` | OUT | 50040–50042 + CHECK/FK hataları |
| `sp_rezervasyon_kontrol` | §5.7.2 | — (yalnız trigger'lardan) | 50001, 50003–50005 |

**SP-1 mantığı:** `oda.durum <> 'BAKIMDA'` AND tip filtresi AND `kapasite >= COALESCE(p_kisi,1)` AND `NOT EXISTS (çakışan, IPTAL olmayan rezervasyon)`; `toplam_tutar = fn_oda_ucreti(tip, p_giris, p_cikis)`. `oda.durum`'un DOLU/TEMIZLIKTE olması sonucu etkilemez (K10).

**SP-2 mantığı:** konaklama → rezervasyon → oda JOIN'i ile tip ve tarihler bulunur (yoksa 50040); `p_oda_tutari = fn_oda_ucreti(...)`; `p_hizmet_tutari = SUM(adet*birim_fiyat)` (yoksa 0); `p_odenen = SUM(odeme.tutar)` (yoksa 0); `p_toplam = oda + hizmet`.

**SP-3 mantığı:** recursive CTE ile 12 ay; her ay için `ay_basi = MAKEDATE(p_yil,1) + INTERVAL (ay-1) MONTH`, `sonraki_ay_basi`. `dolu_gece = SUM(GREATEST(0, DATEDIFF(LEAST(cikis, sonraki_ay_basi), GREATEST(giris, ay_basi))))` (yalnız `ONAYLI` ve `TAMAMLANDI`); ay sınırını aşan rezervasyonlar gece bazında doğru bölünür. `kapasite_gece = oda_sayisi × gun_sayisi`; `doluluk_orani = ROUND(100*dolu_gece/kapasite_gece, 2)`; `gelir = SUM(odeme.tutar)` (ödeme zamanının ayına göre, nakit esası); `odeme_adedi = COUNT(odeme)`.

**sp_checkin akışı:** `START TRANSACTION` → rezervasyonu `FOR UPDATE` oku (yok: 50030) → `durum<>'ONAYLI'`: 50031 → `CURDATE() < giris OR CURDATE() >= cikis`: 50032 → konaklama var: 50033 → odayı `FOR UPDATE` oku, `durum<>'BOS'`: 50034 → `INSERT konaklama(rezervasyon_id, giris_zamani=NOW(), giris_personel_id)` (T2a odayı DOLU yapar) → `p_konaklama_id = LAST_INSERT_ID()` → `COMMIT`. Hata yakalayıcı sp_checkout ile aynıdır.

#### 5.7.5 View'lar (PDF 2 ister, sistem 4 view içerir)
View'lar `CREATE OR REPLACE VIEW` ile tanımlanır; "bugün" kavramı **yalnızca** view içinde `CURDATE()` ile hesaplanır (Java "bugün" parametresi göndermez). Tam SQL Ek C'dedir.

| # | View | Sütunlar (sıra ve ad sabit; DTO eşlemesi bunlara göre) | Mantık | PDF maddesi |
|---|---|---|---|---|
| V1 | `v_bugun_giris_cikis` | `hareket, rezervasyon_id, konaklama_id, misafir_id, misafir_ad_soyad, telefon, oda_id, oda_no, giris_tarihi, cikis_tarihi, kisi_sayisi, rezervasyon_durumu, islem_durumu` | `UNION ALL` iki kol. **GIRIS:** `giris_tarihi = CURDATE()` ve `durum IN ('ONAYLI','TAMAMLANDI')`, konaklama `LEFT JOIN`; `islem_durumu = IF(konaklama yok,'BEKLIYOR','TAMAMLANDI')`. **CIKIS:** `cikis_tarihi = CURDATE()`, konaklama `INNER JOIN` (check-in yapılmamışsa çıkış olamaz); `islem_durumu = IF(cikis_zamani IS NULL,'BEKLIYOR','TAMAMLANDI')`. `misafir_ad_soyad = CONCAT(ad,' ',soyad)` | (1) bugün giriş/çıkış |
| V2 | `v_oda_durum` | `oda_id, oda_no, kat, tip_adi, durum, son_temizlik_tarihi, aktif_konaklama_id, aktif_misafir, planlanan_cikis` | Tüm odalar; `son_temizlik_tarihi = MAX(temizlik_kaydi.tarih)` yalnız `durum='TAMAMLANDI'` (korelasyonlu alt sorgu); açık konaklama (`cikis_zamani IS NULL`) türetilmiş tabloyla `LEFT JOIN` | (2) oda durumu + son temizlik |
| V3 | `v_rezervasyon_detay` | `rezervasyon_id, misafir_id, misafir_ad_soyad, misafir_eposta, oda_id, oda_no, tip_adi, giris_tarihi, cikis_tarihi, gece_sayisi, kisi_sayisi, durum, olusturma_zamani, oda_tutari, konaklama_id` | rezervasyon ⋈ misafir ⋈ oda ⋈ oda_tipi, konaklama `LEFT JOIN`; `oda_tutari = fn_oda_ucreti(...)`; `gece_sayisi = DATEDIFF` | rezervasyon listeleri |
| V4 | `v_misafir_gecmis` | `misafir_id, konaklama_id, rezervasyon_id, oda_no, tip_adi, giris_tarihi, cikis_tarihi, giris_zamani, cikis_zamani, oda_tutari, hizmet_tutari, odenen_tutar` | Yalnız kapanmış konaklamalar (`cikis_zamani IS NOT NULL`); hizmet ve ödeme toplamları korelasyonlu alt sorgularla (`COALESCE(...,0)`) | misafirin geçmiş konaklamaları |

Java tarafı view'lardan her zaman `WHERE` ile filtreleyerek okur (ör. `SELECT * FROM v_rezervasyon_detay WHERE misafir_id = ? ORDER BY olusturma_zamani DESC`). View içine parametre gömmek veya view'ı Java'da yeniden yazmak YASAK.

### 5.8 Check-out TRANSACTION tasarımı (Tuzak #1)

**Neden kilitlenme / hata 1442 olmaz:** Hata 1442 yalnızca bir trigger, kendisini tetikleyen ifadenin kullandığı tabloyu değiştirmeye çalıştığında oluşur. Tasarımda:
- `UPDATE konaklama` → `trg_konaklama_au` → **`oda`** tablosunu günceller (farklı tablo ✔)
- `INSERT odeme` → `trg_odeme_ai` → **`islem_log`** tablosuna yazar (farklı tablo ✔)
- `UPDATE rezervasyon` → `trg_rezervasyon_bu` (yalnız SELECT; durum değişikliğinde kontrol çalışmaz) + `trg_rezervasyon_au` → **`islem_log`** (farklı tablo ✔)

**Neden trigger etkisi de geri alınır:** InnoDB'de trigger, tetikleyen ifadeyle **aynı transaction içinde** çalışır. Trigger'ın yaptığı `UPDATE oda` ve `INSERT islem_log` da transaction'ın parçasıdır; `ROLLBACK` hepsini geri alır. Bu, §5.10 TX testleriyle kanıtlanmıştır (oda transaction içinde `TEMIZLIKTE` görünür, ROLLBACK sonrası `DOLU`'ya döner; log sayısı değişmez).

**`sp_checkout` ZORUNLU iskelet:**
```sql
CREATE PROCEDURE sp_checkout(IN p_konaklama_id INT UNSIGNED, IN p_personel_id INT UNSIGNED,
                             IN p_tutar DECIMAL(10,2), IN p_odeme_turu VARCHAR(5), OUT p_odeme_id INT UNSIGNED)
BEGIN
  DECLARE v_rezervasyon_id INT UNSIGNED;
  DECLARE v_cikis DATETIME;
  DECLARE v_oda, v_hizmet, v_toplam, v_odenen DECIMAL(10,2);
  DECLARE v_msg VARCHAR(255);
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;   -- trigger etkileri (oda TEMIZLIKTE, islem_log satırları) dahil her şey geri alınır
    RESIGNAL;   -- orijinal errno/mesaj çağırana aynen iletilir
  END;

  START TRANSACTION;
  -- Adım 0: kilitle + doğrula
  SELECT k.rezervasyon_id, k.cikis_zamani INTO v_rezervasyon_id, v_cikis
    FROM konaklama k WHERE k.id = p_konaklama_id FOR UPDATE;
  -- v_rezervasyon_id IS NULL → 50040 ; v_cikis IS NOT NULL → 50041
  -- Adım 1: konaklamayı kapat  → trg_konaklama_au → oda TEMIZLIKTE
  UPDATE konaklama SET cikis_zamani = GREATEST(NOW(), giris_zamani + INTERVAL 1 SECOND),
                       cikis_personel_id = p_personel_id
   WHERE id = p_konaklama_id;
  -- Adım 2: ödemeyi kaydet     → trg_odeme_ai → islem_log
  INSERT INTO odeme (konaklama_id, tutar, odeme_turu, odeme_zamani) VALUES (p_konaklama_id, p_tutar, p_odeme_turu, NOW());
  SET p_odeme_id = LAST_INSERT_ID();
  -- Adım 3: hesap kapanışını doğrula
  CALL sp_konaklama_tutar(p_konaklama_id, v_oda, v_hizmet, v_toplam, v_odenen);
  -- v_odenen <> v_toplam → SIGNAL 50042 'ERR_ODEME_TUTARI: odenmesi gereken <kalan>, gelen <p_tutar>'
  -- Adım 4: rezervasyonu tamamla → trg_rezervasyon_au → islem_log
  UPDATE rezervasyon SET durum = 'TAMAMLANDI' WHERE id = v_rezervasyon_id;
  COMMIT;
END
```
Adım sırası bilinçlidir: doğrulama (Adım 3) yazma adımlarından **sonra** gelir; bu yüzden eksik ödeme hatası, trigger'ı tetiklemiş bir UPDATE'i ve log yazmış bir INSERT'i geri almak zorunda kalır. ROLLBACK kanıtı buna dayanır.

**Kontrollü hata senaryosu (video ve test):** `p_tutar` olarak borçtan farklı bir değer (ör. `100.00`) gönderilir → Adım 1 ve 2 çalışır, Adım 3'te `50042` → EXIT HANDLER → ROLLBACK. Sonra: `konaklama.cikis_zamani` hâlâ NULL, oda hâlâ `DOLU`, `odeme` satırı yok, `islem_log` satır sayısı aynı (yalnızca `islem_log.id` AUTO_INCREMENT'inde bir boşluk kalır: InnoDB auto-increment değerleri geri alınmaz; videoda "satır geri alındı ama sayaç ilerledi" diye gösterilebilir). Ayrıca videoda SP'siz "elle kanıt" gösterilir: `START TRANSACTION; UPDATE konaklama …; SELECT oda.durum (→ TEMIZLIKTE); ROLLBACK; SELECT oda.durum (→ DOLU)`. Bu, trigger etkisinin transaction'ın parçası olduğunu doğrudan gösterir.

**Spring tarafı kuralı (kritik):** `sp_checkout` ve `sp_checkin` transaction'ı **kendisi** yönetir. Bu SP'leri çağıran servis metodu `@Transactional(propagation = Propagation.NOT_SUPPORTED)` ile işaretlenir. Bir Spring transaction'ı içinden çağırmak **YASAK**: MySQL'de `START TRANSACTION` açık transaction'ı **örtük olarak COMMIT eder**, dış transaction sessizce bölünür. Sınıf seviyesinde `@Transactional` kullanmak bu yüzden checkout/checkin servis sınıflarında YASAK.

### 5.9 Eşzamanlılık (gizli tuzak)
REPEATABLE READ'de trigger içindeki düz `SELECT` anlık görüntüden (snapshot) okur. İki istek aynı anda aynı odayı ayırtırsa ikisi de "çakışma yok" görüp ikisi de eklenebilir (çifte rezervasyon). Çözüm (§5.7.2): (1) oda satırı `FOR UPDATE` ile kilitlenir, ikinci istek birincinin COMMIT'ini bekler; (2) çakışma sorgusu `FOR SHARE` kilitli okumadır, her zaman son commit'li veriyi görür. Doğrulama: A oturumu rezervasyon ekleyip 3 sn bekler; B oturumu 1 sn sonra çakışan kayıt ekler → B, A'nın COMMIT'ine kadar bekler ve `50001` alır (test edildi). Adımlar `database/tests/50_concurrency_test.md` dosyasına yazılır.

### 5.10 SQL test sözleşmesi (`database/tests/`)
Script'ler `mysql -uotel_app -potel_app123 --force -t --default-character-set=utf8mb4 otel_db < database/tests/<dosya>.sql` ile çalıştırılır. Her test öncesi bir `SELECT '--- <TEST-ID>: <açıklama> ---'` satırı basılır. Beklenen sonuç tutmuyorsa adım tamamlanmış sayılmaz. Testler taze seed'li veritabanında, sırayla çalıştırılır.

| Test ID | Dosya | İşlem | Beklenen |
|---|---|---|---|
| DB-S01 | 10 | Tablo sayısı `information_schema.tables` (otel_db, BASE TABLE) | 13 |
| DB-S02 | 10 | Trigger / routine / view sayıları | trigger 14, function 1, procedure 6, view 4 |
| DB-S03 | 10 | Seed sayıları (oda, misafir, rezervasyon, konaklama, odeme, konaklama_hizmeti, temizlik_kaydi, sezon_fiyati) | 20, 50, 200, 138, 128, 144, 129, 18 |
| DB-S04 | 10 | `rezervasyon` durum dağılımı | TAMAMLANDI 128, ONAYLI 47, IPTAL 13, BEKLEMEDE 12 |
| DB-S05 | 10 | `oda` durum dağılımı | BOS 8, DOLU 10, BAKIMDA 1, TEMIZLIKTE 1 |
| DB-S06 | 10 | `islem_log` satır sayısı | 0 |
| DB-T01 | 20 | Oda 1'e `CURDATE()+1 → +3` INSERT | `ERROR 50001 … ERR_CAKISMA … #<id>` |
| DB-T02 | 20 | Oda 1'e `CURDATE()+2 → +4` INSERT (bitişik) | başarılı |
| DB-T03 | 20 | DB-T02 kaydının girişini `CURDATE()+1`'e UPDATE | `50001` |
| DB-T04 | 20 | DB-T02'yi IPTAL yap, aynı aralığa yeni INSERT | başarılı (iptal edilen çakışma sayılmaz) |
| DB-T05 | 20 | DB-T02'yi `IPTAL → ONAYLI` | `50008` |
| DB-T06 | 20 | Oda 2'ye (Standart, kapasite 2) `kisi_sayisi=3` | `50003` |
| DB-T07 | 20 | Oda 18'e (BAKIMDA) INSERT | `50005` |
| DB-T08 | 20 | `cikis = giris` INSERT | `ERROR 3819 … ck_rezervasyon_tarih` |
| DB-T09 | 20 | Standart için yaz sezonuyla çakışan sezon INSERT | `50010` |
| DB-T10 | 20 | `islem_log` son satırlar | DB-T02 INSERT, DB-T04 UPDATE (BEKLEMEDE→IPTAL), DB-T04 yeni INSERT görünür |
| DB-P01 | 30 | `v_bugun_giris_cikis` | 4 GIRIS (oda 101–104, BEKLIYOR) + 4 CIKIS (oda 105, 201–203, BEKLIYOR) |
| DB-P02 | 30 | `v_oda_durum` | 20 satır; 10 satırda `aktif_konaklama_id` dolu; `son_temizlik_tarihi` tüm satırlarda dolu |
| DB-P03 | 30 | `CALL sp_bos_odalar(CURDATE(), CURDATE()+2, NULL, 2)` | 9 oda: 105, 201, 202, 203 (3000.00), 305 (5000.00), 401, 402, 404, 405 (8000.00)* |
| DB-P04 | 30 | `fn_oda_ucreti` 3 örnek (§5.7.1) | 30000.00, 4500.00, 6750.00 |
| DB-P05 | 30 | `CALL sp_aylik_rapor(YEAR(CURDATE()))` | 12 satır; en az 4 ayda `dolu_gece > 0` ve `gelir > 0` |
| DB-P06 | 30 | Oda 105'in açık konaklaması için `sp_konaklama_tutar` | `p_toplam = p_oda_tutari + p_hizmet_tutari`, `p_odenen = 0.00` |
| DB-P07 | 30 | `CALL sp_checkin(<oda 101'in bugünkü rezervasyonu>, 1, @k)` | `@k` dolu, oda 101 `DOLU`; ikinci çağrı `50033` |
| DB-P08 | 30 | Gelecek tarihli rezervasyona `sp_checkin` | `50032` |
| DB-X01 | 40 | Elle kanıt: `START TRANSACTION; UPDATE konaklama SET cikis_zamani=NOW(), cikis_personel_id=1 …; SELECT oda.durum; ROLLBACK; SELECT oda.durum;` | önce `TEMIZLIKTE`, sonra `DOLU` |
| DB-X02 | 40 | `CALL sp_checkout(<oda 105 konaklama>, 1, 100.00, 'NAKIT', @o)` | `50042`; sonra cikis_zamani NULL, oda DOLU, rezervasyon ONAYLI, odeme 0, log sayısı değişmemiş |
| DB-X03 | 40 | Doğru tutarla `sp_checkout` (tutar `sp_konaklama_tutar`'dan) | başarılı; oda TEMIZLIKTE, rezervasyon TAMAMLANDI, odeme 1, log +2 (odeme INSERT, rezervasyon UPDATE) |
| DB-X04 | 40 | Aynı konaklamaya tekrar `sp_checkout` | `50041` |
| DB-X05 | 40 | Kapanmış konaklamaya `konaklama_hizmeti` INSERT | `50020` |
| DB-X06 | 40 | Oda 105'e `temizlik_kaydi` (TAMAMLANDI) | oda `BOS` |

\* DB-P03 tutarları bugünün tarihine göre sezona düşerse değişir (ör. 20 Aralık–5 Ocak arası test edilirse 2 katı). Oda listesi değişmez.

### 5.11 Seed veri kuralları (`database/05_seed.sql`) — Sercan
Tüm tarihler `CURDATE()`'e göre **göreli** üretilir (`RAND()` YASAK; sonuç her çalıştırmada aynı olmalı). Seed, trigger'lar **açıkken** yüklenir; böylece seed'in kendisi çakışmasızlık testinden geçer.

**Sabit veriler:**
- `oda_tipi`: (1) Standart, kapasite 2, 1500.00 · (2) Deluxe, 3, 2500.00 · (3) Suit, 4, 4000.00
- `oda` (20): `i = 1..20` → `oda_no = CONCAT(FLOOR((i-1)/5)+1, '0', ((i-1)%5)+1)` (101–105, 201–205, 301–305, 401–405), `kat = FLOOR((i-1)/5)+1`, tip: i≤10 Standart, 11–15 Deluxe, 16–20 Suit. `oda.id = i`.
- `sezon_fiyati` (18): her oda tipi × yıl ∈ {Y-1, Y, Y+1} (Y = `YEAR(CURDATE())`): "Yaz Y" 01.06–31.08, fiyat ×1.5; "Yılbaşı Y" 20.12.Y–05.01.Y+1, fiyat ×2.0. Diğer tarihler temel fiyata düşer (fallback'i gösterir).
- `ek_hizmet` (5): Kahvaltı 350, Spa 900, Otopark 200, Oda Servisi 450, Çamaşırhane 250.
- `personel` (6, sabit id): 1 Ayşe Demir RESEPSIYON · 2 Mehmet Kaya RESEPSIYON · 3 Fatma Şahin KAT_GOREVLISI · 4 Ali Yıldız KAT_GOREVLISI · 5 Zeynep Arslan YONETICI · 6 Emre Çelik RESEPSIYON.
- `misafir` (50): `i = 1..50`; ad = `ELT(1+(i-1)%10, Ahmet, Elif, Can, Merve, Burak, Selin, Kerem, Deniz, Oğuz, Ece)`, soyad = `ELT(1+FLOOR((i-1)/10), Aydın, Öztürk, Koç, Polat, Erdem)`; `i%10=0` → PASAPORT `CONCAT('U', LPAD(i*7919, 8, '0'))`, diğerleri TC `CONCAT('1', LPAD(i*104729, 10, '0'))`; telefon `CONCAT('05', LPAD(300000000+i*1237, 9, '0'))`; eposta `misafirNN@ornek.com` (NN = 2 haneli i); doğum `1960-01-01 + i*211 gün`.
- `kullanici` (8), şifre hepsi `Sifre123!`, hash `$2a$10$fepCiCiqN/58ZVIxeZExk.7cC.aQjwZtjSuQXcNUw63xyTFto1Ulq`: `yonetici`(YONETICI, personel 5), `resepsiyon1`(RESEPSIYON, 1), `resepsiyon2`(RESEPSIYON, 2), `misafir01`…`misafir05` (MISAFIR, misafir 1–5).

**Rezervasyon üretimi:** geçici prosedür `sp_seed_rezervasyon()` çalıştırılır ve hemen `DROP` edilir. Oda `r = 1..20`, her oda için `k = 0..9` → **200 rezervasyon**. `misafir_id = ((r-1)*10 + k) % 50 + 1`; `kisi_sayisi = 1 + ((r+k) % kapasite)`; `olusturma_zamani = LEAST(TIMESTAMP(giris - (10+(r+k)%20) gün, '12:00:00'), NOW() - 1 saat)`.
- `k ≠ 7`: `giris = CURDATE() + (ELT(k+1, -100,-85,-70,-55,-40,-25,-12, 0, 10, 25) + r%3)` gün; `gece = 2 + (r+k)%3`. Durum: k≤6 → `(r*3+k)%11=0` ise IPTAL, değilse TAMAMLANDI; k=8 → ONAYLI; k=9 → r çift ise BEKLEMEDE, tek ise ONAYLI.
- `k = 7` ("bugün" senaryoları):

| Odalar | giris | gece | durum | konaklama | Amaç |
|---|---|---|---|---|---|
| 1–4 | bugün | 2 | ONAYLI | yok | Bugün girişler → check-in demosu |
| 5–8 | bugün−3 | 3 | ONAYLI | açık | Bugün çıkışlar → check-out + ROLLBACK demosu |
| 9–14 | bugün−1 | 3 | ONAYLI | açık | İçerideki misafirler (oda DOLU) |
| 15–17 | bugün+3 | 3 | ONAYLI | yok | Yakın gelecek |
| 18 | bugün+3 | 2 | IPTAL | yok | İptal örneği |
| 19–20 | bugün+5 | 2 | BEKLEMEDE | yok | Onay + e-posta demosu |

Aralıklar matematiksel olarak çakışmaz (ardışık tabanlar arası ≥ 10 gün, `r%3 ≤ 2`, gece ≤ 4).
- TAMAMLANDI ve açık (k=7, oda 5–14) rezervasyonlara `konaklama`: `giris_zamani = giris 14:00 + (r*7 % 120) dk`; kapalılarda `cikis_zamani = cikis 10:00 + (k*13 % 90) dk`; `giris_personel_id = 1 + r%2`, `cikis_personel_id = 2 - r%2` (açıklarda NULL).
- Ek hizmet: `(r+k)%2=0` → Kahvaltı × gece (tarih giris_zamani+18 saat); `(r+k)%3=0` → Otopark × gece (+2 saat); `(r+k)%5=0` → Spa × 1 (+20 saat). `birim_fiyat` `ek_hizmet`'ten kopyalanır.
- Kapalı konaklamalara `odeme`: `tutar = fn_oda_ucreti(...) + hizmet toplamı`, tür `k%2=0 → KART` değilse `NAKIT`, `odeme_zamani = cikis_zamani`; ve `temizlik_kaydi` (TAMAMLANDI, personel `3 + k%2`, `cikis_zamani + 2 saat`).
- Son adımlar: açık konaklaması olmayan odalar `BOS`; oda 18'e `BAKIM_GEREKLI` temizlik kaydı (trigger → BAKIMDA); oda 19 `UPDATE … 'TEMIZLIKTE'` (temizlik demosu); en sonda `TRUNCATE TABLE islem_log` (seed gürültüsü silinir, videoda yalnızca canlı işlemler görünür).

Beklenen sonuç DB-S03/S04/S05 testleridir.

### 5.12 İndeks performans deneyi (Tuzak #5) — Sercan
**Problem:** 200 rezervasyonda hem indeksli hem indekssiz sorgu < 1 ms sürer; süre farkı ölçüm gürültüsünde kaybolur. Raporda yalnızca bu veriyi göstermek "fark yok" sonucunu verir.

**Deney tasarımı (iki katmanlı):**
1. **Plan kanıtı (gerçek veri, otel_db):** `ALTER TABLE rezervasyon ALTER INDEX idx_rez_giris INVISIBLE;` → `EXPLAIN SELECT * FROM rezervasyon WHERE giris_tarihi = CURDATE();` → `type=ALL, rows=200`; `VISIBLE` yap → `type=ref, key=idx_rez_giris, rows≈4`. MySQL 8 **invisible index** özelliği, indeksi silip yeniden oluşturmadan optimizer'dan gizler (deney temiz ve geri alınabilir).
2. **Süre kanıtı (benchmark, ayrı şema `otel_bench`):** `database/bench/99_index_benchmark.sql` otel_db'ye dokunmadan 2.000 oda, 200.000 misafir, 500.000 çakışmasız rezervasyon üretir (recursive CTE, `cte_max_recursion_depth = 1000000`), indeksleri oluşturur, `ANALYZE TABLE` çalıştırır. `sp_olc` prosedürü her sorguyu `PREPARE` eder, 1 kez ısındırır, **20 kez** çalıştırıp `NOW(6)` farkıyla ortalama ms hesaplar ve `bench_sonuc` tablosuna yazar. Önce 4 indeks `INVISIBLE` (indekssiz), sonra `VISIBLE` (indeksli) ölçülür; sonunda karşılaştırma tablosu basılır. Her sorgunun iki durumdaki `EXPLAIN ANALYZE` çıktısı da rapora eklenir.

| Kod | Sorgu | İlgili indeks |
|---|---|---|
| Q1 | `oda_id = 1377 AND durum <> 'IPTAL' AND '2025-06-10' < cikis AND '2025-06-14' > giris` | idx_bench_rez_oda_tarih |
| Q2 | `giris_tarihi = '2025-06-08'` (2.000 eşleşme) | idx_bench_rez_giris |
| Q3 | `eposta = 'misafir123456@ornek.com'` | uq_bench_misafir_eposta |
| Q4 | `oda_no = 'B01377'` | uq_bench_oda_no |

Referans ölçüm (8.0.46, bu belgenin hazırlandığı ortam; makineye göre değişir, **oran** önemlidir):

| Kod | İndekssiz ort. ms | İndeksli ort. ms | Hızlanma |
|---|---|---|---|
| Q1 | 70.97 | 0.044 | ≈1600× |
| Q2 | 41.46 | 0.167 | ≈250× |
| Q3 | 32.22 | 0.010 | ≈3200× |
| Q4 | 0.244 | 0.010 | ≈24× (2.000 satırlık küçük tablo: fark küçük, bu da rapora yorum olarak yazılır) |

Rapor `docs/benchmark-sonuclari.md`: makine bilgisi, tablo boyutları, iki tablo (plan + süre), EXPLAIN ANALYZE çıktıları, yorum ("küçük tabloda optimizer tam tarama yapsa da fark hissedilmez; veri büyüdükçe O(n) tarama ile O(log n) B-tree araması arasındaki fark katlanır").

---

## 6. Backend

### 6.1 Paket ağacı (ZORUNLU)
```
backend/src/main/java/com/otel/
├── OtelApplication.java                 # main: TimeZone.setDefault("Europe/Istanbul")
├── config/        OpenApiConfig, AsyncConfig (@EnableAsync), ClockConfig (Clock bean, Europe/Istanbul), CorsConfig
├── security/      SecurityConfig, JwtService, JwtAuthFilter, AppPrincipal (record), RestAuthEntryPoint (401), RestAccessDeniedHandler (403)
├── exception/     ErrorCode (enum, §5.6), BusinessException, NotFoundException, ApiError (record), GlobalExceptionHandler (@RestControllerAdvice), SqlErrorTranslator
├── entity/        OdaTipi, Oda, SezonFiyati, Misafir, Personel, Kullanici, Rezervasyon, Konaklama (@Immutable), EkHizmet, KonaklamaHizmeti, Odeme (@Immutable), TemizlikKaydi
│   └── enums/     OdaDurum, RezervasyonDurum, Rol, Gorev, OdemeTuru, TemizlikDurum, KimlikTuru
├── repository/    *Repository (JpaRepository) — §6.3'te JPA olarak işaretli işlemler için
├── dao/           ProcedureDao (SP çağrıları), ViewDao (view okumaları), LogDao (islem_log)  ← JdbcTemplate / SimpleJdbcCall
├── service/       AuthService, MusaitlikService, RezervasyonService, KonaklamaService, TemizlikService, RaporService, LogService,
│                  admin/ OdaTipiService, OdaService, SezonFiyatiService, EkHizmetService, PersonelService
├── mail/          MailService, RezervasyonOnaylandiEvent (record), RezervasyonMailListener
├── dto/           request/ ve response/ (yalnız Java record), mapper/ (statik eşleme)
└── controller/    AuthController, OdaTipiController, MusaitlikController, RezervasyonController, KonaklamaController,
                   ResepsiyonController, TemizlikController, PersonelLookupController, admin/ (Admin*Controller), RaporController, LogController
backend/src/main/resources/  application.yml, application-test.yml, logback-spring.xml
backend/src/test/java/com/otel/  (bkz. SKILLS.md §1.9)
```

### 6.2 `application.yml` (ZORUNLU anahtarlar)
```yaml
server:
  port: 8080
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/otel_db?connectionTimeZone=SERVER&characterEncoding=UTF-8&useSSL=false&allowPublicKeyRetrieval=true
    username: otel_app
    password: otel_app123
    hikari:
      maximum-pool-size: 10
      auto-commit: true
  jpa:
    hibernate:
      ddl-auto: none
    open-in-view: false
    properties:
      hibernate.format_sql: false
  sql:
    init:
      mode: never
  jackson:
    serialization:
      write-dates-as-timestamps: false
    default-property-inclusion: always
  mail:
    host: localhost
    port: 1025
    properties:
      mail.smtp.auth: false
      mail.smtp.starttls.enable: false
app:
  jwt:
    secret: ${JWT_SECRET:ZGV2LXNlY3JldC1rZXktZW4tYXotMzItYnl0ZS1vbG1hbGktb3RlbC1wcm9qZXNp}   # Base64, ≥ 32 byte
    expiration-minutes: 480
  mail:
    from: "Otel Rezervasyon <rezervasyon@otel.local>"
    enabled: true
  cors:
    allowed-origins: http://localhost:5173
springdoc:
  swagger-ui:
    path: /swagger-ui.html
```

### 6.3 Veri erişim stratejisi — ORM mi, SP/View mi? (Tuzak #4, kesin tablo)
Kural: **Basit tek-tablo CRUD → JPA. İş kuralı, hesaplama, çok tablolu okuma veya transaction → SP / View / Function (JdbcTemplate).** `@Procedure` (Spring Data) **YASAK**: OUT parametreli ve result set'li SP'lerde MySQL sürücüsüyle davranışı tutarsızdır. Result set dönen SP'ler `jdbcTemplate.query("CALL sp_x(?,?,?,?)", rowMapper, args)` ile, OUT parametreli SP'ler `SimpleJdbcCall` + `.withoutProcedureColumnMetaDataAccess()` + açık `declareParameters(...)` ile çağrılır.

| İşlem | Uç nokta | Mekanizma | DB nesnesi |
|---|---|---|---|
| Kayıt ol | POST /api/auth/register | JPA (`MisafirRepository`, `KullaniciRepository`, tek `@Transactional`) | misafir, kullanici |
| Giriş | POST /api/auth/login | JPA `findByKullaniciAdi` | kullanici |
| Oda tipleri listesi | GET /api/oda-tipleri | JPA | oda_tipi |
| **Boş oda arama** | GET /api/odalar/musait | **SP** `CALL sp_bos_odalar` | SP-1 + fn_oda_ucreti |
| **Fiyat teklifi** | GET /api/odalar/{id}/fiyat | **Function** `SELECT fn_oda_ucreti(...)` | fn_oda_ucreti |
| Rezervasyon oluştur | POST /api/rezervasyonlar | JPA `saveAndFlush` (**trigger T1a/T3a çalışır**) → ardından **View** ile detay okunur | rezervasyon, v_rezervasyon_detay |
| **Rezervasyonlarım / resepsiyon listesi / tekil** | GET /api/rezervasyonlar/benim, GET /api/rezervasyonlar, GET /api/rezervasyonlar/{id} | **View** | v_rezervasyon_detay |
| İptal / onay | PUT /api/rezervasyonlar/{id}/iptal, /onayla | JPA durum güncelleme (**T1b + T3b çalışır**) | rezervasyon |
| **Geçmiş konaklamalar** | GET /api/konaklamalar/gecmis | **View** | v_misafir_gecmis |
| **Bugün giriş/çıkış** | GET /api/resepsiyon/bugun | **View** | v_bugun_giris_cikis |
| **Oda durum panosu** | GET /api/odalar/durum | **View** | v_oda_durum |
| **Check-in** | POST /api/konaklamalar/checkin | **SP** `sp_checkin` (**T2a**) | sp_checkin |
| Ek hizmet ekle | POST /api/konaklamalar/{id}/hizmetler | JPA (**T5 çalışır**) | konaklama_hizmeti |
| Konaklama hizmet listesi | GET /api/konaklamalar/{id}/hizmetler | JPA (fetch join ile ek_hizmet adı) | konaklama_hizmeti |
| **Hesap (tutar)** | GET /api/konaklamalar/{id}/hesap | **SP** `sp_konaklama_tutar` | SP-2 |
| **Check-out (TRANSACTION)** | POST /api/konaklamalar/{id}/checkout | **SP** `sp_checkout` (**T2b, T3**) | sp_checkout |
| Temizlik kaydı | POST /api/temizlik | JPA (**T2c çalışır**) | temizlik_kaydi |
| Personel lookup | GET /api/personel?gorev= | JPA | personel |
| Yönetici CRUD (oda tipi, oda, ek hizmet, personel) | /api/admin/... | JPA | ilgili tablolar |
| Sezon fiyatı CRUD | /api/admin/sezon-fiyatlari | JPA (**T4 çalışır**) | sezon_fiyati |
| Oda durum değişikliği | PATCH /api/admin/odalar/{id}/durum | JdbcTemplate `UPDATE oda SET durum=? WHERE id=? AND durum IN ('BOS','BAKIMDA')` | oda |
| **Aylık rapor** | GET /api/admin/raporlar/aylik | **SP** `sp_aylik_rapor` | SP-3 |
| İşlem logları | GET /api/admin/islem-loglari | JdbcTemplate SELECT | islem_log |

**Entity kuralları:**
- `Oda.durum` → `@Column(updatable = false)`. Oda durumunu trigger'lar yönetir; JPA'nın kirli-kontrol ile eski bir değeri geri yazması böylece imkânsızdır. Tek manuel yol PATCH uç noktasıdır.
- `Rezervasyon.olusturmaZamani`, `Kullanici.olusturmaZamani` → `@Column(insertable = false, updatable = false)` (DB DEFAULT doldurur).
- `Konaklama`, `Odeme` → `@org.hibernate.annotations.Immutable` (yazma yalnız SP'lerle).
- Tüm ilişkiler `FetchType.LAZY`; controller'a entity dönmek YASAK (DTO zorunlu). `open-in-view=false` olduğundan lazy alanlar servis içinde DTO'ya dönüştürülür.
- SP çağrısından sonra aynı istek içinde JPA ile aynı satırı okumak YASAK (persistence context bayat kalır); SP sonrası veri View/JdbcTemplate ile okunur.

### 6.4 Hata yanıtı ve eşleme
**Tek hata formatı (tüm 4xx/5xx):**
```json
{
  "timestamp": "2026-12-04T15:56:23",
  "status": 409,
  "kod": "ERR_CAKISMA",
  "mesaj": "Seçilen oda bu tarihlerde dolu.",
  "detay": "oda bu tarihlerde dolu (cakisan rezervasyon #8)",
  "path": "/api/rezervasyonlar",
  "alanHatalari": []
}
```
`alanHatalari` yalnızca doğrulama hatasında dolar: `[{"alan": "girisTarihi", "mesaj": "bugünden önce olamaz"}]`.

**`SqlErrorTranslator`**: Herhangi bir istisnanın `getCause()` zincirini dolaşır, ilk `java.sql.SQLException`'ı bulur. `getSQLState()=="45000"` ise `getErrorCode()` (MYSQL_ERRNO) → `ErrorCode` enum; `detay` = MESSAGE_TEXT'in ilk `": "` sonrası. Diğer errno'lar §5.6 alt satırına göre. Bulunamazsa `null` döner.

**`GlobalExceptionHandler` sırası:**
| İstisna | HTTP | kod |
|---|---|---|
| `MethodArgumentNotValidException`, `ConstraintViolationException`, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | 400 | ERR_DOGRULAMA |
| `BusinessException(ErrorCode)` | enum'daki | enum'daki |
| `NotFoundException` | 404 | ERR_BULUNAMADI |
| `AccessDeniedException` (servis sahiplik kontrolü dahil) | 403 | ERR_YETKISIZ |
| `DataAccessException`, `JpaSystemException`, `PersistenceException` → `SqlErrorTranslator` sonuç verdiyse | §5.6 | §5.6 |
| Diğer her şey | 500 | ERR_SUNUCU (detay **gösterilmez**, yalnız loglanır) |
Filtre seviyesindeki 401 (`ERR_KIMLIK`: token yok/geçersiz/süresi dolmuş) ve 403 aynı JSON formatını `RestAuthEntryPoint` / `RestAccessDeniedHandler` ile döner.

### 6.5 Güvenlik
- Stateless, CSRF kapalı, `SessionCreationPolicy.STATELESS`, `BCryptPasswordEncoder(10)`.
- JWT: HS256, `sub` = kullanıcı id (string); claim'ler `kullaniciAdi`, `rol`, `misafirId` (nullable), `personelId` (nullable), `adSoyad`; süre 480 dk. Header: `Authorization: Bearer <token>`.
- `JwtAuthFilter` token'ı doğrular, `AppPrincipal(Integer id, String kullaniciAdi, Rol rol, Integer misafirId, Integer personelId, String adSoyad)` oluşturur; yetki `ROLE_<rol>`.
- `@EnableMethodSecurity`; her controller metodunda `@PreAuthorize("hasRole('...')")` / `hasAnyRole(...)` ZORUNLU. URL bazlı kural yalnızca: `permitAll` → `/api/auth/register`, `/api/auth/login`, `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**`, `/actuator/health`; geri kalan her şey `authenticated()`.
- `personelId` ve `misafirId` **asla istekten alınmaz**, her zaman `@AuthenticationPrincipal AppPrincipal`'dan gelir (istemcinin başkası adına işlem yapması engellenir).
- CORS: yalnız `http://localhost:5173`, metotlar GET/POST/PUT/PATCH/DELETE/OPTIONS, `Authorization` ve `Content-Type` başlıkları.

### 6.6 REST API kataloğu (sözleşme)
Genel: JSON camelCase; tarih `"YYYY-MM-DD"`; tarih-saat `"YYYY-MM-DDTHH:mm:ss"` (bölgesiz); para JSON **number** (2 ondalık, Java `BigDecimal`); liste uç noktaları sayfalama yapmaz (veri küçük) — istisna loglar (`limit`). Başarılı oluşturma `201`, silme `204`. Rol kısaltmaları: **M** = MISAFIR, **R** = RESEPSIYON, **Y** = YONETICI, **∗** = herkese açık.

#### A. Kimlik
| # | Method | URL | Rol | Request | Response | Hata |
|---|---|---|---|---|---|---|
| A1 | POST | /api/auth/register | ∗ | `RegisterRequest` | 201 `AuthResponse` | 400 doğrulama, 409 ERR_TEKRAR_KAYIT |
| A2 | POST | /api/auth/login | ∗ | `LoginRequest` | 200 `AuthResponse` | 401 ERR_KIMLIK |
| A3 | GET | /api/auth/me | M,R,Y | — | 200 `KullaniciDto` | 401 |

```jsonc
// RegisterRequest
{ "kullaniciAdi": "ilhan.k",            // ^[a-z0-9_.]{3,30}$ (küçük harfe çevrilir)
  "sifre": "Sifre123!",                 // 8–64 karakter, en az 1 harf + 1 rakam
  "ad": "İlhan", "soyad": "Kaya",       // 2–50
  "kimlikTuru": "TC",                   // TC | PASAPORT
  "kimlikNo": "12345678901",            // TC: ^[1-9][0-9]{10}$, PASAPORT: ^[A-Z0-9]{6,20}$
  "telefon": "05321234567",             // ^0[0-9]{10}$
  "eposta": "ilhan@ornek.com",          // @Email, küçük harfe çevrilir
  "dogumTarihi": "2002-05-14" }         // @Past, yaş ≥ 18
// LoginRequest
{ "kullaniciAdi": "misafir01", "sifre": "Sifre123!" }
// AuthResponse
{ "token": "eyJhbGciOiJIUzI1NiJ9...", "tokenTipi": "Bearer", "bitisZamani": "2026-12-04T23:56:23",
  "kullanici": { "id": 4, "kullaniciAdi": "misafir01", "rol": "MISAFIR", "misafirId": 1, "personelId": null, "adSoyad": "Ahmet Aydın" } }
// KullaniciDto = AuthResponse.kullanici
```

#### B. Misafir akışı
| # | Method | URL | Rol | Request | Response | DB |
|---|---|---|---|---|---|---|
| B1 | GET | /api/oda-tipleri | M,R,Y | — | 200 `OdaTipiDto[]` | JPA |
| B2 | GET | /api/odalar/musait?giris=2026-12-10&cikis=2026-12-13&odaTipiId=2&kisi=2 | M,R,Y | query (`odaTipiId`, `kisi` opsiyonel) | 200 `MusaitOdaDto[]` | sp_bos_odalar |
| B3 | GET | /api/odalar/{odaId}/fiyat?giris=&cikis= | M,R,Y | query | 200 `FiyatDto` | fn_oda_ucreti |
| B4 | POST | /api/rezervasyonlar | M | `RezervasyonOlusturRequest` | 201 `RezervasyonDto` | JPA + trigger + view |
| B5 | GET | /api/rezervasyonlar/benim | M | — | 200 `RezervasyonDto[]` (olusturma_zamani DESC) | v_rezervasyon_detay |
| B6 | PUT | /api/rezervasyonlar/{id}/iptal | M (kendi), R, Y | — | 200 `RezervasyonDto` | JPA + trigger |
| B7 | GET | /api/konaklamalar/gecmis | M | — | 200 `GecmisKonaklamaDto[]` (cikis_zamani DESC) | v_misafir_gecmis |

```jsonc
// OdaTipiDto
{ "id": 2, "tipAdi": "Deluxe", "kapasite": 3, "aciklama": "Geniş, balkonlu oda", "temelFiyat": 2500.00 }
// MusaitOdaDto
{ "odaId": 15, "odaNo": "305", "kat": 3, "odaTipiId": 2, "tipAdi": "Deluxe", "kapasite": 3, "geceSayisi": 3, "toplamTutar": 7500.00 }
// FiyatDto
{ "odaId": 15, "giris": "2026-12-10", "cikis": "2026-12-13", "geceSayisi": 3, "toplamTutar": 7500.00 }
// RezervasyonOlusturRequest  (misafirId JWT'den gelir)
{ "odaId": 15, "girisTarihi": "2026-12-10", "cikisTarihi": "2026-12-13", "kisiSayisi": 2 }
// RezervasyonDto  (v_rezervasyon_detay satırı)
{ "id": 203, "misafirId": 1, "misafirAdSoyad": "Ahmet Aydın", "misafirEposta": "misafir01@ornek.com",
  "odaId": 15, "odaNo": "305", "tipAdi": "Deluxe", "girisTarihi": "2026-12-10", "cikisTarihi": "2026-12-13",
  "geceSayisi": 3, "kisiSayisi": 2, "durum": "BEKLEMEDE", "olusturmaZamani": "2026-12-04T16:02:11",
  "odaTutari": 7500.00, "konaklamaId": null }
// GecmisKonaklamaDto  (v_misafir_gecmis satırı)
{ "konaklamaId": 1, "rezervasyonId": 1, "odaNo": "101", "tipAdi": "Standart", "girisTarihi": "2026-08-27", "cikisTarihi": "2026-08-30",
  "girisZamani": "2026-08-27T14:07:00", "cikisZamani": "2026-08-30T10:00:00",
  "odaTutari": 6750.00, "hizmetTutari": 0.00, "odenenTutar": 6750.00 }
```
B4 servis kuralları (DB'ye gitmeden önce): `girisTarihi >= bugün` (K13) değilse 400 ERR_DOGRULAMA; `cikis > giris` ve ≤ 30 gece DTO doğrulamasında. Çakışma/kapasite/bakım kontrolü **yalnızca** DB trigger'ındadır; servis bunları tekrar kontrol etmez (tek doğruluk kaynağı). B6 sahiplik/tarih kuralları K14; ihlal → 403 ERR_YETKISIZ veya 409 `ERR_IPTAL_EDILEMEZ` ("Bu rezervasyon artık iptal edilemez."; ErrorCode enum'una Java tarafında eklenir, errno'suz).

#### C. Resepsiyon akışı
| # | Method | URL | Rol | Request | Response | DB |
|---|---|---|---|---|---|---|
| C1 | GET | /api/resepsiyon/bugun | R,Y | — | 200 `BugunHareketDto[]` | v_bugun_giris_cikis |
| C2 | GET | /api/rezervasyonlar?durum=BEKLEMEDE&tarih=2026-12-04 | R,Y | query (ikisi de opsiyonel; `tarih` verilirse `giris <= tarih < cikis`) | 200 `RezervasyonDto[]` (giris ASC) | v_rezervasyon_detay |
| C3 | GET | /api/rezervasyonlar/{id} | M (kendi), R, Y | — | 200 `RezervasyonDto` | v_rezervasyon_detay |
| C4 | PUT | /api/rezervasyonlar/{id}/onayla | R,Y | — | 200 `RezervasyonDto` + e-posta (§8.1) | JPA + trigger |
| C5 | POST | /api/konaklamalar/checkin | R,Y | `{ "rezervasyonId": 8 }` | 201 `{ "konaklamaId": 139, "rezervasyonId": 8, "odaNo": "101" }` | sp_checkin |
| C6 | GET | /api/konaklamalar/{id}/hizmetler | R,Y | — | 200 `KonaklamaHizmetDto[]` | JPA |
| C7 | POST | /api/konaklamalar/{id}/hizmetler | R,Y | `{ "ekHizmetId": 1, "adet": 2 }` (adet 1–100) | 201 `KonaklamaHizmetDto` | JPA + T5 |
| C8 | GET | /api/konaklamalar/{id}/hesap | R,Y | — | 200 `HesapDto` | sp_konaklama_tutar |
| C9 | POST | /api/konaklamalar/{id}/checkout | R,Y | `CheckoutRequest` | 200 `CheckoutDto` | **sp_checkout** |
| C10 | GET | /api/odalar/durum | R,Y | — | 200 `OdaDurumDto[]` (oda_no ASC) | v_oda_durum |
| C11 | POST | /api/temizlik | R,Y | `{ "odaId": 19, "personelId": 3, "durum": "TAMAMLANDI" }` | 201 `{ "id": 130, "odaId": 19, "odaDurum": "BOS" }` | JPA + T2c |
| C12 | GET | /api/personel?gorev=KAT_GOREVLISI | R,Y | query | 200 `PersonelDto[]` | JPA |
| C13 | GET | /api/ek-hizmetler | R,Y | — | 200 `EkHizmetDto[]` | JPA |

```jsonc
// BugunHareketDto
{ "hareket": "CIKIS", "rezervasyonId": 48, "konaklamaId": 34, "misafirId": 50, "misafirAdSoyad": "Ece Erdem",
  "telefon": "05300061850", "odaId": 5, "odaNo": "105", "girisTarihi": "2026-12-01", "cikisTarihi": "2026-12-04",
  "kisiSayisi": 1, "rezervasyonDurumu": "ONAYLI", "islemDurumu": "BEKLIYOR" }      // islemDurumu: BEKLIYOR | TAMAMLANDI
// KonaklamaHizmetDto
{ "id": 145, "konaklamaId": 34, "ekHizmetId": 1, "hizmetAdi": "Kahvaltı", "adet": 2, "birimFiyat": 350.00, "tutar": 700.00, "tarih": "2026-12-04T16:10:00" }
// HesapDto
{ "konaklamaId": 34, "odaTutari": 4500.00, "hizmetTutari": 1650.00, "toplam": 6150.00, "odenen": 0.00, "kalan": 6150.00 }
// CheckoutRequest
{ "tutar": 6150.00, "odemeTuru": "KART" }              // tutar > 0, 2 ondalık; odemeTuru NAKIT | KART
// CheckoutDto
{ "konaklamaId": 34, "odemeId": 130, "tutar": 6150.00, "odemeTuru": "KART", "odaDurumu": "TEMIZLIKTE" }
// OdaDurumDto
{ "odaId": 5, "odaNo": "105", "kat": 1, "tipAdi": "Standart", "durum": "DOLU", "sonTemizlikTarihi": "2026-11-28T13:18:00",
  "aktifKonaklamaId": 34, "aktifMisafir": "Ece Erdem", "planlananCikis": "2026-12-04" }
// PersonelDto
{ "id": 3, "ad": "Fatma", "soyad": "Şahin", "gorev": "KAT_GOREVLISI", "iseGirisTarihi": "2021-09-01", "kullaniciAdi": null }
// EkHizmetDto
{ "id": 1, "hizmetAdi": "Kahvaltı", "birimFiyat": 350.00 }
```
C9 hata örneği (videodaki ROLLBACK): `tutar: 100.00` → **409** `{"kod":"ERR_ODEME_TUTARI","mesaj":"Ödeme tutarı kalan borca eşit değil.","detay":"odenmesi gereken 6150.00, gelen 100.00", ...}`; ardından C10'da oda 105 hâlâ `DOLU`, C8'de `odenen: 0.00`.
C11: seçilen `personelId`'nin görevi KAT_GOREVLISI değilse 400 ERR_DOGRULAMA (servis).

#### D. Yönetici
Hepsi rol **Y**. Liste `GET` → 200 dizi; `POST` → 201 DTO; `PUT /{id}` → 200 DTO; `DELETE /{id}` → 204 (referans varsa 409 ERR_KAYIT_KULLANIMDA).

| # | Kaynak | URL | Request gövdesi (POST/PUT) | Not |
|---|---|---|---|---|
| D1 | Oda tipi | /api/admin/oda-tipleri | `{ "tipAdi": "Deluxe", "kapasite": 3, "aciklama": "...", "temelFiyat": 2500.00 }` | |
| D2 | Oda | /api/admin/odalar | `{ "odaNo": "106", "kat": 1, "odaTipiId": 1 }` | Response `OdaDto {id, odaNo, kat, odaTipiId, tipAdi, durum}`; POST'ta durum `BOS`; PUT durumu değiştirmez |
| D3 | Oda durumu | PATCH /api/admin/odalar/{id}/durum | `{ "durum": "BAKIMDA" }` | Yalnız `BOS↔BAKIMDA`; aksi 409 `ERR_DURUM_GECISI` ("Bu durum değişikliğine izin verilmiyor.") |
| D4 | Sezon fiyatı | /api/admin/sezon-fiyatlari | `{ "odaTipiId": 1, "sezonAdi": "Bahar 2027", "baslangicTarihi": "2027-04-01", "bitisTarihi": "2027-05-15", "gecelikFiyat": 1800.00 }` | T4 → 409 ERR_SEZON_CAKISMA. Response ayrıca `tipAdi` |
| D5 | Ek hizmet | /api/admin/ek-hizmetler | `{ "hizmetAdi": "Spa", "birimFiyat": 900.00 }` | |
| D6 | Personel | /api/admin/personel | `{ "ad": "Emre", "soyad": "Çelik", "gorev": "RESEPSIYON", "iseGirisTarihi": "2025-05-05", "hesap": { "kullaniciAdi": "resepsiyon3", "sifre": "Sifre123!", "rol": "RESEPSIYON" } }` | `hesap` alanı null olabilir; KAT_GOREVLISI için hesap verilirse 400. Personel + kullanici tek `@Transactional`. PUT `hesap`'ı yok sayar. DELETE: önce kullanici sonra personel silinir; referans varsa 409 |
| D7 | Aylık rapor | GET /api/admin/raporlar/aylik?yil=2026 | — | 200 `AylikRaporDto[]` (12 eleman) — sp_aylik_rapor |
| D8 | İşlem logları | GET /api/admin/islem-loglari?tablo=rezervasyon&limit=100 | — | `tablo` opsiyonel (`rezervasyon`/`odeme`), `limit` 1–500 (vars. 100), id DESC |

```jsonc
// AylikRaporDto
{ "ay": 11, "gunSayisi": 30, "kapasiteGece": 600, "doluGece": 109, "dolulukOrani": 18.17, "odemeAdedi": 36, "gelir": 287100.00 }
// IslemLogDto  (eskiDeger/yeniDeger JSON nesnesi olarak döner, string değil)
{ "id": 6, "tabloAdi": "rezervasyon", "islem": "UPDATE", "kayitId": 48,
  "eskiDeger": { "durum": "ONAYLI" }, "yeniDeger": { "durum": "TAMAMLANDI" }, "dbKullanici": "otel_app@172.18.0.1", "islemZamani": "2026-12-04T15:56:23.000" }
```

### 6.7 Swagger
`OpenApiConfig` bir `bearerAuth` (HTTP bearer, JWT) güvenlik şeması tanımlar; tüm controller'lara `@SecurityRequirement(name="bearerAuth")` (auth hariç) ve her metoda `@Operation(summary=...)` eklenir. Swagger UI'dan login → token → "Authorize" akışı videoda gösterilebilir.

---

## 7. Frontend

### 7.1 Klasör yapısı (ZORUNLU)
```
frontend/
├── index.html  package.json  vite.config.ts  tsconfig.json  tailwind.config.js  postcss.config.js  .env.example
├── public/mockServiceWorker.js          # npx msw init public/ --save
└── src/
    ├── main.tsx                          # VITE_API_MOCK=true ise MSW worker'ı başlat, sonra render
    ├── App.tsx                           # Router + QueryClientProvider + Toaster
    ├── api/
    │   ├── client.ts                     # axios instance (baseURL '/api', token interceptor, 401 → logout)
    │   ├── types.ts                      # §6.6'daki TÜM DTO'ların birebir TS karşılığı (tek kaynak)
    │   └── endpoints.ts                  # her uç nokta için tipli fonksiyon (authApi, misafirApi, resepsiyonApi, adminApi)
    ├── mocks/
    │   ├── browser.ts                    # setupWorker(...handlers)
    │   ├── handlers.ts                   # §6.6'daki her uç nokta için handler
    │   └── fixtures.ts                   # örnek veriler (§6.6 örnekleri + seed'e benzer 20 oda)
    ├── auth/      AuthContext.tsx, ProtectedRoute.tsx (rol kontrolü)
    ├── components/ Layout.tsx, Navbar.tsx, Button.tsx, Input.tsx, Select.tsx, Table.tsx, Modal.tsx, Badge.tsx, Card.tsx, EmptyState.tsx, ErrorBox.tsx
    ├── lib/       labels.ts (enum → Türkçe etiket), format.ts (para: tr-TR TRY, tarih: GG.AA.YYYY), errors.ts (ApiError → toast)
    └── pages/
        ├── auth/       GirisPage.tsx, KayitPage.tsx
        ├── misafir/    OdaAraPage.tsx, RezervasyonlarimPage.tsx, GecmisPage.tsx
        ├── resepsiyon/ BugunPage.tsx, RezervasyonlarPage.tsx, KonaklamaPage.tsx, OdaDurumPage.tsx
        └── yonetici/   OdaTipleriPage.tsx, OdalarPage.tsx, SezonFiyatlariPage.tsx, EkHizmetlerPage.tsx, PersonelPage.tsx, RaporlarPage.tsx, IslemLogPage.tsx
```
`vite.config.ts`: `server.port = 5173`, `server.proxy['/api'] = 'http://localhost:8080'`. Token `localStorage['otel_token']`, kullanıcı `localStorage['otel_kullanici']`.

### 7.2 Sayfa ağacı ve rotalar
| Rota | Rol | Sayfa | İçerik / kullanılan uç noktalar |
|---|---|---|---|
| `/giris` | herkes | GirisPage | A2; başarıda role göre yönlendirme: M → `/misafir/ara`, R → `/resepsiyon/bugun`, Y → `/yonetici/raporlar` |
| `/kayit` | herkes | KayitPage | A1 formu, alan bazlı hata gösterimi (`alanHatalari`) |
| `/misafir/ara` | M | OdaAraPage | Tarih aralığı + oda tipi (B1) + kişi → B2 sonuç tablosu (oda no, tip, gece, toplam ₺) → "Rezervasyon Yap" modalı → B4; 409 ERR_CAKISMA toast'ı |
| `/misafir/rezervasyonlarim` | M | RezervasyonlarimPage | B5 tablosu, durum rozeti, uygunsa "İptal" (onay modalı) → B6 |
| `/misafir/gecmis` | M | GecmisPage | B7 tablosu (oda, tarihler, oda/hizmet/ödenen tutar) |
| `/resepsiyon/bugun` | R,Y | BugunPage | C1 iki tablo: **Bugün Girişler** ("Check-in" → C5) ve **Bugün Çıkışlar** ("Hesap / Check-out" → `/resepsiyon/konaklama/:id`) |
| `/resepsiyon/rezervasyonlar` | R,Y | RezervasyonlarPage | C2 filtreli liste, "Onayla" (C4), "İptal" (B6) |
| `/resepsiyon/konaklama/:id` | R,Y | KonaklamaPage | C8 hesap kartı, C6 hizmet tablosu, "Hizmet Ekle" formu (C13 + C7), **Check-out formu**: tutar (C8'deki `kalan` ile önceden doldurulur, düzenlenebilir) + ödeme türü → C9 |
| `/resepsiyon/odalar` | R,Y | OdaDurumPage | C10 kart ızgarası (renk: BOS yeşil, DOLU kırmızı, TEMIZLIKTE sarı, BAKIMDA gri), TEMIZLIKTE kartında "Temizlik Kaydı" modalı (C12 + C11) |
| `/yonetici/oda-tipleri` … `/yonetici/personel` | Y | CRUD sayfaları | D1–D6: tablo + "Yeni" modal formu + satırda Düzenle/Sil; Odalar sayfasında BOS↔BAKIMDA anahtarı (D3) |
| `/yonetici/raporlar` | Y | RaporlarPage | Yıl seçici → D7 → **Grafik 1:** `BarChart` doluluk oranı (%) aylık; **Grafik 2:** `LineChart` gelir (₺) aylık; altta 12 satırlık özet tablo |
| `/yonetici/islem-loglari` | Y | IslemLogPage | D8 tablosu, tablo filtresi, eski→yeni JSON farkı |
| `*` | — | 404 | |

Yönetici, resepsiyon sayfalarına da erişir (navbar'da iki grup). Her sayfada: yükleniyor iskeleti, boş durum (`EmptyState`), hata kutusu (`ErrorBox`).

### 7.3 Paralel çalışma: mock sözleşmesi (Tuzak #6)
1. **Tek kaynak:** §6.6'daki JSON örnekleri sözleşmedir. Sercan 1. gün `src/api/types.ts`'i bu örneklerden yazar; İlhan Java `record`'larını **aynı alan adlarıyla** yazar. Alan adı değişikliği yalnızca önce SPEC.md güncellenerek yapılır (SKILLS.md §4.4).
2. **MSW:** `.env.development` içinde `VITE_API_MOCK=true` iken tarayıcı istekleri MSW'ye gider; handler'lar §6.6 örneklerini ve hata senaryolarını döner. Zorunlu mock hata senaryoları: B4'te `odaId=1` → 409 ERR_CAKISMA; C9'da `tutar` ≠ `kalan` → 409 ERR_ODEME_TUTARI; token yokken herhangi bir korumalı uç nokta → 401. Böylece hata UI'ı backend'den önce yazılır.
3. **Entegrasyon:** Backend bir uç nokta grubunu bitirince (ROADMAP'teki gün), Sercan `VITE_API_MOCK=false` yapıp aynı ekranı gerçek API ile test eder. MSW handler'ları silinmez (demo/yedek).
4. **Sözleşme kontrolü:** 9. gün `GET http://localhost:8080/v3/api-docs` çıktısındaki şema alan adları `types.ts` ile karşılaştırılır; farklar SPEC'e göre düzeltilir.

---

## 8. Ek puan modülleri

### 8.1 E-posta bildirimi (rezervasyon onayında)
- Tetik: C4 `onayla` başarılı olduğunda `RezervasyonService.onayla()` (`@Transactional`) içinde `ApplicationEventPublisher.publishEvent(new RezervasyonOnaylandiEvent(rezervasyonId))`.
- Dinleyici: `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async` → `MailService.onayMailiGonder(id)`. Gerekçe: e-posta yalnızca DB COMMIT'inden **sonra** gider; SMTP hatası rezervasyonu geri almaz ve HTTP yanıtını bekletmez.
- `MailService`: `JavaMailSender` + `MimeMessageHelper(UTF-8)`; alıcı `v_rezervasyon_detay.misafir_eposta`; konu `Rezervasyonunuz onaylandı – #<id>`; HTML gövde (Java text block + `formatted`): misafir adı, rezervasyon no, oda no + tip, giriş/çıkış (GG.AA.YYYY), gece, kişi, oda tutarı (₺, tr-TR), "Giriş saati 14:00, çıkış saati 11:00". Şablon motoru (Thymeleaf) YASAK.
- Hata: istisna yakalanır, `event=MAIL_FAILED` loglanır, yeniden fırlatılmaz. Başarı: `event=MAIL_SENT`. `app.mail.enabled=false` ise gönderim atlanır (testlerde).
- Doğrulama: Mailpit arayüzü `http://localhost:8025`'te mail görünür (videoda gösterilir).

### 8.2 Raporların grafikle gösterimi
`RaporlarPage`: Recharts `ResponsiveContainer` içinde (1) `BarChart` — X: ay adı (Oca…Ara), Y: `dolulukOrani` (0–100, `%` biçimli), (2) `LineChart` — X: ay, Y: `gelir` (`₺` biçimli, tr-TR). Tooltip'ler Türkçe. Yıl seçici varsayılan bugünün yılı. Veri yalnızca D7'den gelir (frontend hesap yapmaz).

---

## 9. Puan tablosu ↔ teslim eşlemesi

| Bileşen (puan) | Teslim ve kanıt |
|---|---|
| DB tasarımı, ER, 3NF, örnek veri (30) | `01_schema.sql`, `docs/er-diyagrami.png`, §5.4 tablosu raporda, `05_seed.sql` (20 oda/50 misafir/200 rezervasyon, DB-S03) |
| Trigger, SP, View, Transaction, indeks (25) | 14 trigger, 6 SP + 1 fonksiyon, 4 view, `sp_checkout`, `database/tests/*` çıktıları, `docs/benchmark-sonuclari.md` |
| Backend API, katmanlı mimari, JWT, yetki (20) | §6.1 paketleri, §6.3 tablosu raporda, `@PreAuthorize` her uç noktada, entegrasyon testleri |
| Frontend (10) | §7.2'deki 3 rolün tüm ekranları |
| Test, video, rapor, GitHub (15) | Postman koleksiyonu + Newman çıktısı, JUnit raporu, YouTube videosu, `docs/rapor/RAPOR.pdf`, temiz branch/commit geçmişi, README |
| Ek puan (+10) | §8.1 e-posta (Mailpit kanıtı), §8.2 grafikler |

---

## Ekler — Doğrulanmış referans SQL

Aşağıdaki dosyalar MySQL 8.0.46 üzerinde sıfırdan yüklenmiş ve §5.10 testlerinin tamamından geçmiştir. Antigravity bu dosyaları **aynen** oluşturur; davranış değiştiren her düzenleme önce bu belgede yapılır (SKILLS.md §4.4). Dosya sahibi değişikliğin sorumlusudur, ama iki ekip üyesi de her satırı sunumda açıklayabilmelidir.

### Ek A — `database/02_functions_procedures.sql` (İlhan; fn_oda_ucreti, sp_rezervasyon_kontrol, SP-1/2/3, sp_checkin, sp_checkout)

```sql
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
```

### Ek B — `database/03_triggers.sql` (İlhan; 14 trigger)

```sql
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
```

### Ek C — `database/04_views.sql` (Sercan; 4 view)

```sql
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
```

### Ek D — `database/05_seed.sql` (Sercan; seed (§5.11 kurallarının birebir uygulaması))

```sql
-- 05_seed.sql — tarihler CURDATE()'e göre göreli üretilir (yükleme günü = "bugün")
USE otel_db;
SET NAMES utf8mb4;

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
```

### Ek E — `database/bench/99_index_benchmark.sql` (Sercan; indeks deneyi (§5.12))

```sql
-- 99_index_benchmark.sql — indeksli / indekssiz sorgu süresi deneyi (otel_db'ye dokunmaz)
SET NAMES utf8mb4;
DROP DATABASE IF EXISTS otel_bench;
CREATE DATABASE otel_bench CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE otel_bench;
SET SESSION cte_max_recursion_depth = 1000000;

CREATE TABLE bench_oda (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  oda_no VARCHAR(10) NOT NULL,
  kat TINYINT NOT NULL
) ENGINE=InnoDB;

CREATE TABLE bench_misafir (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  ad VARCHAR(50) NOT NULL,
  eposta VARCHAR(120) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE bench_rezervasyon (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  misafir_id INT UNSIGNED NOT NULL,
  oda_id INT UNSIGNED NOT NULL,
  giris_tarihi DATE NOT NULL,
  cikis_tarihi DATE NOT NULL,
  durum VARCHAR(12) NOT NULL
) ENGINE=InnoDB;

-- 2.000 oda
INSERT INTO bench_oda (oda_no, kat)
WITH RECURSIVE n (i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 2000)
SELECT CONCAT('B', LPAD(i, 5, '0')), 1 + (i % 20) FROM n;

-- 200.000 misafir
INSERT INTO bench_misafir (ad, eposta)
WITH RECURSIVE n (i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 200000)
SELECT CONCAT('Misafir', i), CONCAT('misafir', i, '@ornek.com') FROM n;

-- 500.000 rezervasyon: 2.000 oda × 250 ardışık, çakışmasız rezervasyon (≈ 3 yıl)
INSERT INTO bench_rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, durum)
WITH RECURSIVE n (i) AS (SELECT 0 UNION ALL SELECT i + 1 FROM n WHERE i < 499999)
SELECT 1 + (i * 7919) % 200000,
       1 + (i % 2000),
       DATE('2024-01-01') + INTERVAL (FLOOR(i / 2000) * 4) DAY,
       DATE('2024-01-01') + INTERVAL (FLOOR(i / 2000) * 4 + 1 + (i % 3)) DAY,
       ELT(1 + (i % 10), 'TAMAMLANDI','TAMAMLANDI','TAMAMLANDI','TAMAMLANDI','TAMAMLANDI','TAMAMLANDI','ONAYLI','ONAYLI','BEKLEMEDE','IPTAL')
  FROM n;

-- Deneyin konusu olan indeksler (otel_db ile aynı tanımlar)
CREATE UNIQUE INDEX uq_bench_oda_no      ON bench_oda (oda_no);
CREATE UNIQUE INDEX uq_bench_misafir_eposta ON bench_misafir (eposta);
CREATE INDEX idx_bench_rez_oda_tarih ON bench_rezervasyon (oda_id, giris_tarihi, cikis_tarihi);
CREATE INDEX idx_bench_rez_giris     ON bench_rezervasyon (giris_tarihi);
ANALYZE TABLE bench_oda, bench_misafir, bench_rezervasyon;

CREATE TABLE bench_sonuc (
  id INT AUTO_INCREMENT PRIMARY KEY,
  sorgu_kodu VARCHAR(10) NOT NULL,
  aciklama VARCHAR(100) NOT NULL,
  indeks VARCHAR(10) NOT NULL,
  tekrar INT NOT NULL,
  toplam_ms DECIMAL(12,3) NOT NULL,
  ortalama_ms DECIMAL(12,3) NOT NULL
) ENGINE=InnoDB;

DELIMITER $$
CREATE PROCEDURE sp_olc(IN p_kod VARCHAR(10), IN p_aciklama VARCHAR(100), IN p_indeks VARCHAR(10),
                        IN p_sql TEXT, IN p_tekrar INT)
BEGIN
  DECLARE i INT DEFAULT 0;
  DECLARE t0 DATETIME(6);
  DECLARE v_us BIGINT;
  SET @olc_sql = p_sql;
  PREPARE s FROM @olc_sql;
  EXECUTE s;                       -- ısınma (buffer pool)
  SET t0 = NOW(6);
  WHILE i < p_tekrar DO
    EXECUTE s;
    SET i = i + 1;
  END WHILE;
  SET v_us = TIMESTAMPDIFF(MICROSECOND, t0, NOW(6));
  DEALLOCATE PREPARE s;
  INSERT INTO bench_sonuc (sorgu_kodu, aciklama, indeks, tekrar, toplam_ms, ortalama_ms)
  VALUES (p_kod, p_aciklama, p_indeks, p_tekrar, v_us / 1000, v_us / 1000 / p_tekrar);
END$$

CREATE PROCEDURE sp_deney(IN p_indeks VARCHAR(10))
BEGIN
  CALL sp_olc('Q1', 'Cakisma kontrolu (oda + tarih araligi)', p_indeks,
    'SELECT COUNT(*) INTO @x FROM bench_rezervasyon WHERE oda_id = 1377 AND durum <> ''IPTAL'' AND DATE(''2025-06-10'') < cikis_tarihi AND DATE(''2025-06-14'') > giris_tarihi', 20);
  CALL sp_olc('Q2', 'Bugun giris yapacaklar (giris_tarihi =)', p_indeks,
    'SELECT COUNT(*) INTO @x FROM bench_rezervasyon WHERE giris_tarihi = DATE(''2025-06-08'')', 20);
  CALL sp_olc('Q3', 'E-posta ile misafir bulma', p_indeks,
    'SELECT id INTO @x FROM bench_misafir WHERE eposta = ''misafir123456@ornek.com''', 20);
  CALL sp_olc('Q4', 'Oda numarasi ile oda bulma', p_indeks,
    'SELECT id INTO @x FROM bench_oda WHERE oda_no = ''B01377''', 20);
END$$

CREATE PROCEDURE sp_indeks_gorunurluk(IN p_gorunur BOOLEAN)
BEGIN
  IF p_gorunur THEN
    ALTER TABLE bench_oda         ALTER INDEX uq_bench_oda_no VISIBLE;
    ALTER TABLE bench_misafir     ALTER INDEX uq_bench_misafir_eposta VISIBLE;
    ALTER TABLE bench_rezervasyon ALTER INDEX idx_bench_rez_oda_tarih VISIBLE;
    ALTER TABLE bench_rezervasyon ALTER INDEX idx_bench_rez_giris VISIBLE;
  ELSE
    ALTER TABLE bench_oda         ALTER INDEX uq_bench_oda_no INVISIBLE;
    ALTER TABLE bench_misafir     ALTER INDEX uq_bench_misafir_eposta INVISIBLE;
    ALTER TABLE bench_rezervasyon ALTER INDEX idx_bench_rez_oda_tarih INVISIBLE;
    ALTER TABLE bench_rezervasyon ALTER INDEX idx_bench_rez_giris INVISIBLE;
  END IF;
END$$
DELIMITER ;

-- Deney: önce indekssiz (INVISIBLE), sonra indeksli (VISIBLE)
CALL sp_indeks_gorunurluk(FALSE);
CALL sp_deney('YOK');
CALL sp_indeks_gorunurluk(TRUE);
CALL sp_deney('VAR');

-- Rapor tablosu
SELECT y.sorgu_kodu, y.aciklama,
       y.ortalama_ms AS indekssiz_ort_ms,
       v.ortalama_ms AS indeksli_ort_ms,
       ROUND(y.ortalama_ms / NULLIF(v.ortalama_ms, 0), 1) AS hizlanma_kat
  FROM bench_sonuc y JOIN bench_sonuc v ON v.sorgu_kodu = y.sorgu_kodu AND v.indeks = 'VAR'
 WHERE y.indeks = 'YOK'
 ORDER BY y.sorgu_kodu;
```

---

## Değişiklik Notu
- **v1.1:** Docker/Testcontainers bağımlılığı kaldırılarak yerel MySQL 8.0 + Homebrew Mailpit + `database/reset_db.sh` (`otel_db` / `otel_db_test`) yapısına geçildi; mevcut repodaki `odev1/` klasörü dokunulmaz olarak eklendi; `50041` hata kodu Java `ErrorCode` enum çakışmasını önlemek için `ERR_ZATEN_CHECKOUT` olarak güncellendi.
