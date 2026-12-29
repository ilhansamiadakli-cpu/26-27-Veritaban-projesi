# Otel Rezervasyon ve Konaklama Yönetim Sistemi

Veritabanı Yönetim Sistemleri dersi projesi kapsamında geliştirilen, tek otel odaklı tam yığın (full-stack) rezervasyon, check-in/check-out, ek hizmet, temizlik, yönetim, grafik raporlama ve e-posta bildirim uygulaması.
- İlhan Sami Adaklı - 455116
- Yusuf Sercan İşci - 455142
- **YouTube Tanıtım Videosu:** https://youtu.be/qU2_bL-3Xxk

## Öne Çıkan Özellikler

- **3NF Veritabanı Mimarisi (`database/`):** 13 normalleştirilmiş `InnoDB` tablosu, 1 gece-bazlı fiyat fonksiyonu (`fn_oda_ucreti`), 6 saklı yordam (`sp_rezervasyon_kontrol`, `sp_bos_odalar`, `sp_konaklama_tutar`, `sp_aylik_rapor`, `sp_checkin`, `sp_checkout`), 14 tetikleyici (çakışma, sezon çakışma, oda durum geçişleri ve JSON denetim logları) ve 4 görünüm (`v_*`).
- **Atomik Check-out & Eşzamanlılık Koruması:** `sp_rezervasyon_kontrol` içinde `FOR UPDATE` / `FOR SHARE` ile yarış koşulu önlemi; `sp_checkout` içinde `START TRANSACTION` / `ROLLBACK` / `RESIGNAL` ile hatalı ödemede tüm değişikliklerin (oda durumu ve `islem_log` dahil) geri alınması.
- **Katmanlı REST API (`backend/`):** Controller → Service → DAO (`JdbcTemplate` / `SimpleJdbcCall`), stateless HS256 JWT kimlik doğrulama, 3 rol (`MISAFIR`, `RESEPSIYON`, `YONETICI`), IDOR koruması, tek merkezden MySQL hata çevirimi (`50001`–`50042`, `1062`, `1451`) ve `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` ile Mailpit e-posta bildirimi.
- **3 Rollü React Arayüzü (`frontend/`):** Misafir oda arama/rezervasyon/geçmiş, Resepsiyon bugün panosu/onay/check-in/hesap/check-out/oda temizlik panosu, Yönetici CRUD ekranları, **Recharts** aylık doluluk (`BarChart`) ve gelir (`LineChart`) grafikleri ile `islem_log` fark inceleme ekranı.

## Teknoloji Yığını

| Katman | Teknolojiler |
|---|---|
| **Veritabanı** | MySQL 8.4 (8.0+ uyumlu, `InnoDB`, `utf8mb4_0900_ai_ci`, `+03:00`) |
| **Backend** | Java 21 (Temurin LTS), Spring Boot 3.5.16, Maven Wrapper (`./mvnw`), Spring JDBC (`JdbcTemplate` / `SimpleJdbcCall`), Spring Security (JWT HS256), Spring Mail, Springdoc OpenAPI |
| **Frontend** | React 18, Vite 6, TypeScript 5, Tailwind CSS 3, TanStack Query 5, Axios, Recharts 2, React Router 6, React Hot Toast |
| **E-posta (Yerel)** | Mailpit (SMTP `1025`, Web UI `http://localhost:8025`) |


## Veritabanı Tasarımı ve ER Diyagramları

Veritabanı, ilişkisel veri modeli ve üçüncü normal form (3NF)
ilkeleri dikkate alınarak tasarlanmıştır.

### Kavramsal Varlık-İlişki Modeli (Chen ER)

Sistemdeki 13 varlık, nitelikler, birincil anahtarlar
ve varlıklar arasındaki ilişkiler Chen notasyonu
kullanılarak modellenmiştir.

![Chen ER Diyagramı](docs/otel_chen-er-diyagrami.png)

### İlişkisel Veritabanı Modeli (EER)

MySQL Workbench Reverse Engineer özelliği kullanılarak
mevcut veritabanı şemasından oluşturulmuştur.

Diyagram; tabloları, sütunları, birincil anahtarları (PK),
yabancı anahtarları (FK) ve tablolar arasındaki
ilişkileri göstermektedir.

![EER Diyagramı](docs/er-diyagrami.png)

### Düzenlenebilir Veritabanı Modeli

[MySQL Workbench Modeli (.mwb)](docs/otel-veritabani-modeli.mwb)

Model dosyası MySQL Workbench üzerinden açılarak
ayrıntılı biçimde incelenebilir ve düzenlenebilir.


## Yerel Kurulum ve Çalıştırma

### 1. MySQL 8.4 Yapılandırması (tek seferlik)

MySQL yapılandırma dosyanızdaki (`my.cnf`) `[mysqld]` bloğuna aşağıdaki satırları ekleyip servisi yeniden başlatın (`brew services restart mysql`):

```ini
[mysqld]
character-set-server = utf8mb4
collation-server = utf8mb4_0900_ai_ci
default-time-zone = '+03:00'
log_bin_trust_function_creators = 1
```

Ardından `root` kullanıcısı ile uygulama hesabını ve yetkilerini oluşturun:

```sql
CREATE USER IF NOT EXISTS 'otel_app'@'localhost' IDENTIFIED BY 'otel_app123';
GRANT ALL PRIVILEGES ON otel_db.* TO 'otel_app'@'localhost';
GRANT ALL PRIVILEGES ON otel_db_test.* TO 'otel_app'@'localhost';
FLUSH PRIVILEGES;
```



### 2. Mailpit Kurulumu ve Başlatma

Rezervasyon onayında giden Türkçe HTML e-postaları canlı incelemek için ayrı bir terminalde Mailpit'i başlatın:

```bash
brew install mailpit
mailpit
```

- **Mailpit Web UI:** `http://localhost:8025`
- **SMTP:** `localhost:1025`

### 3. Veritabanını Sıfırlama ve Seed Yükleme

Şema, fonksiyon/prosedür, tetikleyici, görünüm ve deterministik örnek verileri (20 oda, 50 misafir, 200 rezervasyon) yüklemek için:

```bash
./database/reset_db.sh otel_db
```

Entegrasyon testleri için kullanılan test şemasını sıfırlamak için:

```bash
./database/reset_db.sh otel_db_test
```

### 4. Backend'i Başlatma

`backend/src/main/resources/application.yml` dosyasında hassas bilgiler kaynak kodda tutulmaz; veritabanı kimlik bilgileri (`DB_USERNAME`, `DB_PASSWORD`) ve HS256 imzalama anahtarı (`JWT_SECRET`, en az 256-bit **Base64** kodlu) ortam değişkenlerinden okunur.

**macOS / Linux (zsh / bash):**

```bash
export DB_USERNAME=otel_app
export DB_PASSWORD=otel_app123
export JWT_SECRET=$(openssl rand -base64 32)

cd backend
./mvnw spring-boot:run
```

**Windows (PowerShell):**

```powershell
$env:DB_USERNAME="otel_app"
$env:DB_PASSWORD="otel_app123"
$env:JWT_SECRET=[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))

cd backend
.\mvnw.cmd spring-boot:run
```

> **Not:** `DB_USERNAME` ve `DB_PASSWORD` değerleri, 1. adımda MySQL üzerinde oluşturduğunuz (veya parolasını güncellediğiniz) `otel_app` hesabıyla aynı olmalıdır.

- **API Taban Adresi:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`

### 5. Frontend'i Başlatma

Yeni bir terminalde:

```bash
cd frontend
npm install
npm run dev
```

- **Web Uygulaması:** `http://localhost:5173`

## Demo Giriş Bilgileri

Tüm demo hesapların şifresi **`Sifre123!`** olarak tanımlıdır (`database/05_seed.sql`):

| Kullanıcı Adı | Şifre | Rol | Açılış Ekranı |
|---|---|---|---|
| `yonetici` | `Sifre123!` | `YONETICI` | `/yonetici/raporlar` (Resepsiyon ekranlarına da erişir) |
| `resepsiyon1` | `Sifre123!` | `RESEPSIYON` | `/resepsiyon/bugun` (`resepsiyon2` de kullanılabilir) |
| `misafir01` | `Sifre123!` | `MISAFIR` | `/misafir/ara` (`misafir02`–`misafir05` de kullanılabilir) |

## Önemli Bağlantılar ve Teslim Belgeleri

- **YouTube Tanıtım Videosu:** https://youtu.be/qU2_bL-3Xxk
- **Proje Teslim Raporu (PDF):** [docs/RAPOR.pdf](docs/RAPOR.pdf)
- **Web Arayüzü:** http://localhost:5173
- **Swagger UI (OpenAPI):** http://localhost:8080/swagger-ui.html
- **Mailpit Gelen Kutusu:** http://localhost:8025
- **Mimari Özet ve 15 Savunma Sorusu:** [docs/OZET.md](docs/OZET.md)
- **MySQL `EXPLAIN ANALYZE` İndeks Performans Kanıtları:** [docs/PERFORMANS.md](docs/PERFORMANS.md)
- **Postman v2.1 API Koleksiyonu (50 İstek, Otomatik JWT & `pm.test`):** [docs/otel-api.postman_collection.json](docs/otel-api.postman_collection.json)
- **Veritabanı ve JWT Güvenliği Raporu:** [docs/raporlar/01-veritabani-ve-jwt-guvenligi.md](docs/raporlar/01-veritabani-ve-jwt-guvenligi.md)
- **Veritabanı Test ve Doğrulama Raporu:** [docs/raporlar/02-veritabani-test-raporu.md](docs/raporlar/02-veritabani-test-raporu.md)

## Test ve Doğrulama Komutları (`Makefile`)

| Komut | Açıklama |
|---|---|
| `make db-reset` | `otel_db` veritabanını sıfırlar ve seed verisini yükler |
| `make db-test-reset` | `otel_db_test` test şemasını sıfırlar |
| `make test-db` | `database/tests/10…40` SQL test paketini çalıştırır |
| `make test-be` | Backend birim ve entegrasyon testlerini (`./mvnw verify`) çalıştırır |
| `make check-fe` | Frontend TypeScript, ESLint ve Vite build kontrolünü (`npm run check`) çalıştırır |
| `make run-be` | Backend sunucusunu başlatır |
| `make run-fe` | Frontend geliştirme sunucusunu başlatır |
| `make mailpit` | Yerel Mailpit sunucusunu başlatır |
| `make todo-check` | Kod tabanında kalan işaretlemeleri tarar |

> **Güvenlik Notu:** `backend/src/main/resources/application.yml` dosyasında sabit veritabanı parolası veya varsayılan JWT anahtarı tutulmaz; `DB_USERNAME`, `DB_PASSWORD` ve en az 256-bit Base64 `JWT_SECRET` değerleri çalışma ortamından (`env`) verilir. Yukarıdaki örnek `otel_app123` parolası yalnızca yerel geliştirme içindir; üretim ortamında güçlü ve benzersiz değerler kullanılmalıdır.
