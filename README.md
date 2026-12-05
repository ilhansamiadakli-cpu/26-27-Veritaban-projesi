# Otel Rezervasyon ve Konaklama Yönetim Sistemi

Veritabanı dersi projesi kapsamında geliştirilen tek otel odaklı rezervasyon, check-in/check-out, ek hizmet, temizlik, yönetim ve raporlama uygulaması.

## Teknoloji Yığını

- **Veritabanı:** MySQL 8.0 (`InnoDB`, `utf8mb4_0900_ai_ci`, `+03:00`)
- **Backend:** Java 21 (Temurin LTS), Spring Boot 3.5.16, Maven Wrapper (`./mvnw`), Spring Data JPA + JDBC, Spring Security (JWT HS256), Springdoc OpenAPI
- **Frontend:** React 18, Vite 6, TypeScript 5, Tailwind CSS 3, TanStack Query 5, Recharts 2, MSW 2
- **E-posta (Yerel):** Mailpit (SMTP `1025`, Web UI `http://localhost:8025`)

## Yerel Kurulum Özeti (MySQL 8.0 + Mailpit)

1. **MySQL 8.0 (`my.cnf`):** `[mysqld]` bölümüne aşağıdaki ayarları ekleyin ve servisi yeniden başlatın (`brew services restart mysql`):

   ```ini
   [mysqld]
   character-set-server = utf8mb4
   collation-server = utf8mb4_0900_ai_ci
   default-time-zone = '+03:00'
   log_bin_trust_function_creators = 1
   ```

2. **Veritabanı Kullanıcısı (tek seferlik, `root` ile):**

   ```sql
   CREATE USER IF NOT EXISTS 'otel_app'@'localhost' IDENTIFIED BY 'otel_app123';
   GRANT ALL PRIVILEGES ON otel_db.* TO 'otel_app'@'localhost';
   GRANT ALL PRIVILEGES ON otel_db_test.* TO 'otel_app'@'localhost';
   FLUSH PRIVILEGES;
   ```

3. **Mailpit:**

   ```bash
   brew install mailpit
   mailpit
   ```

   Web arayüzü: `http://localhost:8025` · SMTP portu: `1025`

## Veritabanını Sıfırlama

Şema, fonksiyon/prosedür, trigger, view ve seed verilerini sıfırdan yüklemek için:

```bash
./database/reset_db.sh otel_db
```

Test veritabanı için:

```bash
./database/reset_db.sh otel_db_test
```

## Sık Kullanılan Komutlar (`Makefile`)

- `make db-reset` — `otel_db` veritabanını sıfırlar
- `make db-test-reset` — `otel_db_test` veritabanını sıfırlar
- `make test-db` — `database/tests/10…40` SQL testlerini sırayla çalıştırır
- `make test-be` — Backend birim ve entegrasyon testlerini (`./mvnw -q verify`) çalıştırır
- `make run-be` — Backend uygulamasını başlatır
- `make check-fe` — Frontend tip, lint ve build kontrolünü (`npm run check`) çalıştırır
- `make run-fe` — Frontend geliştirme sunucusunu başlatır
- `make mailpit` — Yerel Mailpit sunucusunu başlatır
- `make todo-check` — Kodda `TODO|FIXME|XXX` taraması yapar

> **Güvenlik Notu:** Yapılandırmadaki varsayılan JWT secret değeri yalnızca yerel geliştirme içindir; üretim ortamında kullanılmamalıdır.
