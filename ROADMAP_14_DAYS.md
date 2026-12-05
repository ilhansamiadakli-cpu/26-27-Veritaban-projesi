# ROADMAP_14_DAYS.md — 14 Günlük Paralel Plan ve 100 Puan Kontrol Listesi
**v1.1** · İlhan (Backend & DB lideri) · Sercan (Frontend & DB) · Kurallar: `SKILLS.md`, sözleşme: `SPEC.md`

**Nasıl okunur:** Her satırdaki adım kimliği (`G05-I2` gibi) Antigravity'ye verilecek tek adımdır (SKILLS §1.2 şablonu). Bir gün bitmeden sonraki güne geçilmez; geciken adım ertesi günün **ilk** işidir. Her faz sonunda "Bitti Tanımı" (DoD) iki kişi birlikte kontrol eder ve `dev → main` merge + tag yapılır.

**Günlük ritim (her gün):** 09:30 kısa senkron (dün/bugün/engel, 10 dk) → adımlar → 18:00 PR'lar → ertesi sabah karşılıklı inceleme + squash merge (SKILLS §4.5).

**Sunum kuralı:** İki kişi de projenin **her** parçasını açıklayabilmeli. Bu yüzden her faz sonunda 30 dk "çapraz anlatım" yapılır: İlhan Sercan'ın, Sercan İlhan'ın yazdığı bir parçayı diğerine anlatır.

---

## Faz özeti

| Faz | Günler | Çıktı | Tag |
|---|---|---|---|
| F0 Kurulum | 1 | Repo, yerel MySQL 8.0 + Mailpit, iskeletler, ortak belge okuması | — |
| F1 Veritabanı | 1–3 | 13 tablo, 14 trigger, 6 SP + 1 fonksiyon, 4 view, seed, SQL testleri | `v0.1-db` |
| F2 Çekirdek akışlar | 3–7 | Güvenlik, hata eşleme, misafir + resepsiyon API'leri ve ekranları, check-in/out | `v0.2-akislar` |
| F3 Yönetim + ek puan | 8–10 | Yönetici CRUD, rapor + grafikler, loglar, e-posta, tam entegrasyon | `v0.3-tam` |
| F4 Test ve sağlamlaştırma | 11–12 | Entegrasyon testleri, Postman/Newman, hata avı, özellik dondurma, rapor taslağı | — |
| F5 Teslim | 13–14 | Benchmark raporu, ER, Postman/Swagger dışa aktarımı, video, rapor PDF | `v1.0-teslim` |

---

## GÜN 1 — Kurulum + şema (F0 + F1 başlangıç)

| Kimlik | İlhan (Backend/DB) | Kimlik | Sercan (Frontend/DB) |
|---|---|---|---|
| G01-I0 | **(Birlikte, 1 saat)** SPEC.md §1, §5, §6.3, §6.6 ve SKILLS.md birlikte okunur; anlaşılmayan her madde not edilir ve çözülür. | G01-S0 | (aynı oturum) |
| G01-I1 | Mevcut GitHub deposunda (`odev1/` korunarak) `main` + `dev` branch kurulumu, branch koruma, `.gitignore` birleştirme, `.editorconfig`, `README.md` iskeleti, `database/reset_db.sh` (SPEC §4.1–4.2), yerel MySQL `my.cnf` + `otel_app` yetkisi, `brew install mailpit`, üç belge commit. Doğrulama: `mysql --version` (8.0.x), `mailpit` çalışıyor (`http://localhost:8025` açılıyor). | G01-S1 | `frontend/` iskeleti: Vite + React + TS (SPEC §2.3 sürümleri, `^` yok), Tailwind, Router, TanStack Query, axios, react-hot-toast, Recharts, MSW (`npx msw init public/ --save`), ESLint, `npm run check` scripti. Doğrulama: `npm run check` 0 hata, `npm run dev` boş Layout'u açıyor. |
| G01-I2 | `database/01_schema.sql` (SPEC §5.3 aynen). Doğrulama: `mysql -uotel_app -potel_app123 < database/01_schema.sql` (veya tüm 01–05 tamamlandığında `./database/reset_db.sh otel_db`) → `SHOW TABLES` 13 tablo; `SHOW CREATE TABLE kullanici` CHECK kısıtlarını gösteriyor. | G01-S2 | `src/api/types.ts`: SPEC §6.6'daki **tüm** request/response tipleri + `ApiError` + enum union tipleri (`'BOS' \| 'DOLU' \| …`). `src/lib/labels.ts` (SPEC §5.2 Türkçe etiketleri). Doğrulama: `npm run typecheck`. |

## GÜN 2 — DB nesneleri (F1)

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G02-I1 | `02_functions_procedures.sql` (SPEC Ek A): `fn_oda_ucreti`, `sp_rezervasyon_kontrol`, `sp_bos_odalar`, `sp_konaklama_tutar`, `sp_aylik_rapor`, `sp_checkin`, `sp_checkout`. Doğrulama: `SHOW PROCEDURE STATUS WHERE Db='otel_db'` → 6; `SELECT fn_oda_ucreti(1,'2030-03-01','2030-03-04')` → 4500.00. | G02-S1 | `04_views.sql` (SPEC Ek C, §5.7.5): 4 view. Doğrulama: her view'dan `SELECT * … LIMIT 5` hatasız (henüz seed yokken boş dönebilir). |
| G02-I2 | `03_triggers.sql` (SPEC Ek B): 14 trigger. Doğrulama: `SHOW TRIGGERS` → 14; elle: aynı odaya çakışan iki INSERT → ikincisi `ERROR 50001`. | G02-S2 | `05_seed.sql` (SPEC §5.11, Ek D). Doğrulama: DB-S03, DB-S04, DB-S05 sayıları birebir. **Not:** seed, trigger'lar açıkken yüklenir; seed çakışmasızlığını trigger kanıtlar. |
| G02-I3 | `docs/video-senaryosu.md` iskeleti (bu belgedeki §Video senaryosu başlıkları) — içerik G13'te dolar. | G02-S3 | `src/components/` temel bileşenleri: Button, Input, Select, Table, Modal, Badge, Card, EmptyState, ErrorBox, Layout, Navbar (henüz rol menüsü statik). Doğrulama: `npm run check`. |

## GÜN 3 — SQL testleri + backend iskeleti (F1 kapanış, F2 başlangıç)

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G03-I1 | `backend/` iskeleti: `pom.xml` (SPEC §2.1; Surefire + Failsafe), Maven Wrapper, `application.yml` (§6.2), `OtelApplication` (TimeZone), `logback-spring.xml` (SKILLS §3.1), `RequestIdFilter` + `REQ_DONE` logu, `ClockConfig`. Doğrulama: `./mvnw spring-boot:run` ayağa kalkıyor, `/actuator/health` UP. | G03-S1 | `database/tests/10_schema_test.sql`, `20_trigger_test.sql`, `30_procedure_view_test.sql`, `40_checkout_tx_test.sql` (SPEC §5.10 tüm DB-* vakaları, her biri başlık satırıyla). Doğrulama: taze DB'de sırayla çalıştır → tüm sonuçlar tabloyla aynı. |
| G03-I2 | `entity/` + `entity/enums/` (13 tablo; SPEC §6.3 entity kuralları: `Oda.durum updatable=false`, `Konaklama/Odeme @Immutable`), `repository/` arayüzleri. `test/it/AbstractIT` (SKILLS §1.9) + `RepositoryIT` (`OdaRepository.count()==20`, `RezervasyonRepository.count()==200`). Doğrulama: `./mvnw -q verify`. | G03-S2 | `database/tests/50_concurrency_test.md`: iki terminalli yarış testi adımları (SPEC §5.9) + bir kez elle çalıştırıp çıktısını dosyaya ekle. `database/demo/video_rollback_demo.sql` (bu belgedeki §Video, Sahne 7a). |
| G03-I3 | `exception/` paketi: `ErrorCode` (SPEC §5.6 + Java kodları), `ApiError`, `BusinessException`, `NotFoundException`, `SqlErrorTranslator`, `GlobalExceptionHandler`; `SqlErrorTranslatorTest` (SKILLS §2.5). Doğrulama: `./mvnw -q test -Dtest=SqlErrorTranslatorTest`. | G03-S3 | MSW altyapısı: `mocks/browser.ts`, `mocks/fixtures.ts` (SPEC §6.6 örnekleri + seed'e benzer 20 oda, 8 bugün hareketi, 12 aylık rapor), boş `handlers.ts`; `main.tsx` `VITE_API_MOCK` koşulu. `api/client.ts` (baseURL `/api`, token interceptor, 401 → logout). Doğrulama: `npm run check`. |

**F1 Bitti Tanımı (Gün 3 akşamı, ikisi birlikte):**
- [ ] `./database/reset_db.sh otel_db` sonrası `tests/10…40` çıktıları SPEC §5.10 ile birebir (ekran görüntüsü `docs/kanit/f1/` altına)
- [ ] Yarış testi B oturumunun `50001` aldığı çıktı `50_concurrency_test.md`'de
- [ ] `SHOW TRIGGERS` 14, routine 7 (6 SP + 1 fonksiyon), view 4, tablo 13
- [ ] Çapraz anlatım: Sercan `sp_checkout`'u ve neden 1442 oluşmadığını, İlhan seed algoritmasını ve `v_bugun_giris_cikis`'i anlatır
- [ ] `dev → main`, tag `v0.1-db`

## GÜN 4 — Güvenlik + kimlik

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G04-I1 | `security/`: `SecurityConfig`, `JwtService`, `JwtAuthFilter` (MDC user/rol), `AppPrincipal`, `RestAuthEntryPoint` (401 JSON, `JWT_REJECTED`), `RestAccessDeniedHandler` (403 JSON, `ACCESS_DENIED`), `CorsConfig`, `OpenApiConfig` (bearerAuth). `JwtServiceTest`. | G04-S1 | `auth/AuthContext.tsx` (token + kullanıcı localStorage), `ProtectedRoute` (rol kontrolü), rol bazlı Navbar menüleri, `App.tsx` tüm rotalar (SPEC §7.2; henüz boş sayfalar). |
| G04-I2 | `AuthController` + `AuthService`: A1, A2, A3 (K15 yaş ≥ 18, kullanıcı adı/e-posta küçük harf, `AUTH_LOGIN_OK/FAILED`). `AuthIT`. Doğrulama: `./mvnw -q verify`; curl ile `misafir01` login token'ı. | G04-S2 | MSW handler'ları A1–A3 (+ yanlış şifre → 401). `GirisPage`, `KayitPage` (alan hataları `alanHatalari`'ndan), role göre yönlendirme. Doğrulama: mock modda `misafir01/Sifre123!` ile giriş → `/misafir/ara`. |

## GÜN 5 — Misafir akışı

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G05-I1 | `dao/ProcedureDao` (`sp_bos_odalar`, `fn_oda_ucreti`), `dao/ViewDao` (v_rezervasyon_detay, v_misafir_gecmis), `OdaTipiController` (B1), `MusaitlikController` + `MusaitlikService` (B2, B3), `MusaitlikIT`. | G05-S1 | MSW handler'ları B1–B7 (B4'te `odaId=1` → 409 ERR_CAKISMA). `OdaAraPage`: arama formu, sonuç tablosu, "Rezervasyon Yap" modalı, 409 toast'ı. |
| G05-I2 | `RezervasyonController` + `RezervasyonService`: B4 (K13, `saveAndFlush`, trigger hatası eşleme), B5, B6 (K14 sahiplik → 403 + `ACCESS_DENIED`), C3. `RezervasyonIT`. | G05-S2 | `RezervasyonlarimPage` (durum rozetleri, iptal onay modalı), `GecmisPage`. `lib/format.ts` (₺ tr-TR, GG.AA.YYYY), `lib/errors.ts`. |
| G05-I3 | `KonaklamaController` B7 (`/api/konaklamalar/gecmis`). Postman için uç nokta listesini Sercan'a ilet (README'deki API tablosu). | G05-S3 | **İlk gerçek entegrasyon:** `VITE_API_MOCK=false` → giriş/kayıt + oda arama gerçek API ile. Farklar SKILLS §4.4 ile SPEC'e göre düzeltilir. |

## GÜN 6 — Resepsiyon (okuma + onay)

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G06-I1 | `ResepsiyonController` C1 (v_bugun_giris_cikis), C2 (filtreli v_rezervasyon_detay), C10 (v_oda_durum), C12 personel lookup, C13 ek hizmet listesi. | G06-S1 | MSW C1–C13 (C9'da tutar ≠ kalan → 409 ERR_ODEME_TUTARI). `BugunPage` (iki tablo, Check-in düğmesi, "Hesap / Check-out" bağlantısı). |
| G06-I2 | C4 onay (yalnız BEKLEMEDE → ONAYLI, değilse 409 `ERR_DURUM_GECISI`), `RezervasyonOnaylandiEvent` yayımlama (dinleyici G09'da). `ResepsiyonIT` (C1, C4 kısmı). | G06-S2 | `RezervasyonlarPage` (durum + tarih filtresi, Onayla/İptal), `OdaDurumPage` (renkli kart ızgarası). |
| G06-I3 | `RezervasyonServiceTest` (Mockito: K13/K14 kenar durumları). | G06-S3 | Misafir sayfalarını gerçek API ile uçtan uca test et (rezervasyon → iptal → listede IPTAL). Bulunan hatalar için dosya sahibine mesaj (SKILLS §4.3). |

## GÜN 7 — Check-in / ek hizmet / check-out (TRANSACTION)

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G07-I1 | `ProcedureDao`: `sp_checkin`, `sp_konaklama_tutar`, `sp_checkout` (`SimpleJdbcCall` + `withoutProcedureColumnMetaDataAccess`). `KonaklamaService`: C5, C8, C9 — `@Transactional(NOT_SUPPORTED)`, `TX_BEGIN/COMMIT/ROLLBACK` logları (SKILLS §3.3). | G07-S1 | `KonaklamaPage`: hesap kartı (C8), hizmet tablosu (C6), hizmet ekle formu (C13 + C7), check-out formu (tutar = `kalan` ön dolu, ödeme türü), 409 sonrası hesabı yeniden çek. |
| G07-I2 | C6, C7 (birim fiyat sunucuda `ek_hizmet`'ten kopyalanır, K7), C11 temizlik (gorev kontrolü). `TxLogger` (JPA transaction'ları için). | G07-S2 | `OdaDurumPage`'e temizlik modalı (C12 + C11). Resepsiyon ekranlarını gerçek API ile test et. |
| G07-I3 | `CheckoutIT` (SKILLS §1.9: ROLLBACK kanıtı dahil) + `ResepsiyonIT` tamamlama (C5). Doğrulama: `./mvnw -q verify` tamamen yeşil. | G07-S3 | Postman koleksiyonu başlangıcı: environment (`baseUrl`, `token_misafir`, `token_resepsiyon`, `token_yonetici`), Auth klasörü (login istekleri token'ı environment'a yazan test script'iyle), Misafir klasörü. |

**F2 Bitti Tanımı (Gün 7 akşamı):**
- [ ] Gerçek API ile (mock kapalı) uçtan uca: misafir kayıt → arama → rezervasyon → resepsiyon onay → check-in → hizmet ekle → yanlış tutarla check-out (409, oda hâlâ DOLU) → doğru tutarla check-out (TEMIZLIKTE) → temizlik (BOS)
- [ ] Konsolda aynı akış için `TX_BEGIN … TX_ROLLBACK errno=50042` ve `TX_COMMIT` satırları görünüyor
- [ ] `./mvnw -q verify` yeşil (AuthIT, MusaitlikIT, RezervasyonIT, ResepsiyonIT, CheckoutIT)
- [ ] `npm run check` yeşil
- [ ] Çapraz anlatım: Sercan `SqlErrorTranslator` + `@Transactional(NOT_SUPPORTED)` gerekçesini; İlhan TanStack Query + MSW yapısını anlatır
- [ ] `dev → main`, tag `v0.2-akislar`

## GÜN 8 — Yönetici CRUD

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G08-I1 | `admin/` servis + controller: D1 oda tipi, D2 oda, D3 oda durumu PATCH (JdbcTemplate, yalnız BOS↔BAKIMDA), D5 ek hizmet. | G08-S1 | MSW D1–D8. `OdaTipleriPage`, `OdalarPage` (BOS↔BAKIMDA anahtarı), `EkHizmetlerPage` (ortak CRUD tablosu + modal form deseni). |
| G08-I2 | D4 sezon fiyatı (T4 hatası eşlenir), D6 personel (+ opsiyonel hesap, tek `@Transactional`, KAT_GOREVLISI'ne hesap → 400). `AdminIT`. | G08-S2 | `SezonFiyatlariPage`, `PersonelPage` (hesap alanları yalnız RESEPSIYON/YONETICI görevinde görünür). |
| — | — | G08-S3 | Postman: Resepsiyon klasörü (C1–C13), her isteğe `pm.test` ile durum kodu + 1 alan kontrolü; negatif vakalar (çakışma 409, yanlış tutar 409). |

## GÜN 9 — Rapor, loglar, e-posta (ek puan)

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G09-I1 | `RaporController` D7 (`sp_aylik_rapor`), `LogController` D8 (`JsonNode` dönüşümü). `RaporIT`. | G09-S1 | `RaporlarPage`: yıl seçici, Recharts `BarChart` (doluluk %), `LineChart` (gelir ₺), özet tablo (SPEC §8.2). |
| G09-I2 | `mail/`: `MailService` (HTML gövde, SPEC §8.1), `RezervasyonMailListener` (`@TransactionalEventListener(AFTER_COMMIT)` + `@Async`), `AsyncConfig` (MDC TaskDecorator), `MAIL_SENT/FAILED`. Doğrulama: C4 sonrası Mailpit'te e-posta. | G09-S2 | `IslemLogPage` (tablo filtresi, eski→yeni JSON gösterimi). |
| G09-I3 | Swagger: tüm controller'lara `@Operation` + `@SecurityRequirement`; `/v3/api-docs` çıktısı Sercan'a. | G09-S3 | **Sözleşme kontrolü:** `/v3/api-docs` şemalarındaki alan adları ↔ `types.ts` karşılaştırması; fark listesi → SPEC'e göre düzeltme isteği. |

## GÜN 10 — Tam entegrasyon günü

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G10-I1 | `YetkiMatrisiIT` (parametrik: tüm uç noktalar × 4 kimlik durumu, SPEC §6.6 rol sütunu). | G10-S1 | Tüm sayfalar `VITE_API_MOCK=false` ile gerçek API'de; her sayfada yükleniyor/boş/hata durumları. |
| G10-I2 | Sercan'ın bulduğu backend hatalarının düzeltmesi (`fix/*`, her biri regresyon testiyle). | G10-S2 | Yönetici sayfaları gerçek API ile; 409 ERR_KAYIT_KULLANIMDA ve ERR_SEZON_CAKISMA mesajlarının UI'da görünmesi. |
| G10-I3 | (Birlikte) Rol başına uçtan uca tur: misafir01, resepsiyon1, yonetici. Bulunan her hata bir satır olarak `docs/hata-listesi.md`'ye. | G10-S3 | (aynı tur) |

**F3 Bitti Tanımı (Gün 10 akşamı):**
- [ ] SPEC §6.6'daki **her** uç nokta çalışıyor ve frontend'de bir ekrana bağlı (yalnız A3 ve C3 ekransız olabilir)
- [ ] Mailpit'te onay e-postası görünüyor (ekran görüntüsü)
- [ ] Rapor grafikleri seed verisiyle dolu en az 4 ay gösteriyor
- [ ] `YetkiMatrisiIT` yeşil; `docs/hata-listesi.md`'de açık "kritik" kalmadı
- [ ] Çapraz anlatım: e-posta neden AFTER_COMMIT; grafik verisi nereden geliyor
- [ ] `dev → main`, tag `v0.3-tam`

## GÜN 11 — Test tamamlama

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G11-I1 | Eksik IT vakaları (SKILLS §1.9 tablosunun tamamı), `SqlErrorTranslatorTest` 25 vaka. `./mvnw verify` raporu: `target/failsafe-reports` + `target/surefire-reports` özet ekran görüntüsü. | G11-S1 | Postman: Yönetici klasörü + Yetki klasörü (tokensiz 401, misafir token'ıyla admin 403); koleksiyon sırası taze seed'de baştan sona tek koşuda geçecek şekilde (yeni rezervasyonlar `+60 gün` sonrası). |
| G11-I2 | `README.md` backend bölümü: gereksinimler (JDK 21, yerel MySQL 8.0, Mailpit), çalıştırma (`./database/reset_db.sh otel_db`), seed kullanıcıları tablosu, Swagger adresi. | G11-S2 | `npx newman run …` → `failed: 0`; çıktı `docs/kanit/newman.txt`. README frontend bölümü. |
| — | — | G11-S3 | UI cilası: boş/hata durumları, form doğrulama mesajları, mobil genişlikte taşma kontrolü (375 px). |

## GÜN 12 — Hata avı, özellik dondurma, rapor taslağı

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G12-I1 | (Birlikte, sabah) **Regresyon günü:** taze `./database/reset_db.sh otel_db` → SQL testleri → `./mvnw verify` → `npm run check` → Newman → elle tam tur. Kırmızı her şey `fix/*` ile kapatılır. | G12-S1 | (aynı) |
| G12-I2 | Rapor bölümleri: mimari şema, katmanlar, §6.3 ORM/SP tablosu, güvenlik/JWT, check-out transaction açıklaması (§5.8), hata eşleme, e-posta. | G12-S2 | Rapor bölümleri: ER açıklaması, §5.4 3NF tablosu, PDF↔fiziksel tablo eşlemesi, seed dağılımı (§5.11), trigger/SP/view listesi ve test çıktıları, frontend ekran görüntüleri. |
| G12-I3 | **18:00 özellik dondurma:** bundan sonra yalnız hata düzeltmesi, test, belge. | G12-S3 | Video provası için `docs/video-senaryosu.md`'yi oku, eksik ekranları bildir. |

**F4 Bitti Tanımı (Gün 12 akşamı):**
- [ ] Dört regresyon komutu (SKILLS §1.5) arka arkaya yeşil
- [ ] `grep -rnE "TODO|FIXME|XXX"` boş
- [ ] Rapor taslağında tüm bölüm başlıkları var, içerik ≥ %80

## GÜN 13 — Benchmark raporu, ER diyagramı, Postman/Swagger dışa aktarımı, video provası

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G13-I1 | **Postman/Swagger dışa aktarımı:** Postman → koleksiyon "Export v2.1" → `postman/Otel.postman_collection.json`, environment → `postman/Otel.local.postman_environment.json` (token değerleri boşaltılmış). Swagger: `curl -s localhost:8080/v3/api-docs > docs/openapi.json`; Swagger UI ekran görüntüsü rapora. Taze seed'de Newman son koşu → `docs/kanit/newman.txt`. | G13-S1 | **İndeks benchmark raporu:** `mysql -uroot -p -t < database/bench/99_index_benchmark.sql` → sonuç tablosu; her sorgu için indeks INVISIBLE/VISIBLE `EXPLAIN ANALYZE` çıktısı; otel_db üzerinde plan kanıtı (SPEC §5.12 madde 1: `ALL → ref`). `docs/benchmark-sonuclari.md`: makine bilgisi (CPU/RAM/OS), tablo boyutları, iki tablo, EXPLAIN çıktıları, yorum. |
| G13-I2 | `docs/video-senaryosu.md` son hâli (bu belgedeki §Video senaryosu + gerçek tıklama sırası). OBS ayarı: 1920×1080, 30 fps, mikrofon testi. | G13-S2 | **ER diyagramı:** MySQL Workbench → *Database › Reverse Engineer* (otel_db, 13 tablo) → kutuları okunur yerleştir (rezervasyon merkezde) → *File › Export › PNG* → `docs/er-diyagrami.png`. Rapora ekle; ilişki kardinaliteleri (1-N, 1-1 konaklama↔rezervasyon, 0..1 kullanici↔misafir/personel) altına yazılı açıklama. |
| G13-I3 | (Birlikte, 1 saat) **Video provası:** senaryo baştan sona, kronometreyle; takılan her nokta not edilir. | G13-S3 | (aynı) |

## GÜN 14 — Video, rapor PDF, teslim

| Kimlik | İlhan | Kimlik | Sercan |
|---|---|---|---|
| G14-I1 | **Çekimden hemen önce:** `./database/reset_db.sh otel_db` (bugünkü giriş/çıkış listesi dolsun), `mailpit` + backend + frontend başlat, tarayıcı/Workbench/Postman/Mailpit sekmelerini senaryo sırasına diz, bildirimleri kapat. | G14-S1 | Rapor PDF: `docs/rapor/RAPOR.md` → PDF (VS Code "Markdown PDF" eklentisi) → `docs/rapor/RAPOR.pdf`; kapak (ders, proje adı, isimler, numaralar, GitHub ve YouTube bağlantıları), içindekiler. |
| G14-I2 | **Video çekimi** (§Video senaryosu, 10–12 dk; anlatım iki kişi dönüşümlü). Kurgu yalnız kesme/birleştirme. YouTube'a "Herkese açık" veya "Liste dışı" yükle; başlık: "Otel Rezervasyon ve Konaklama Yönetim Sistemi – Veritabanı Yönetim Sistemleri Projesi"; açıklamaya GitHub linki ve bölüm zaman damgaları. | G14-S2 | README son hâli: proje özeti, ekran görüntüleri, kurulum, seed kullanıcıları, YouTube linki, rapor linki, klasör yapısı. |
| G14-I3 | `dev → main` son merge, tag `v1.0-teslim`, GitHub Release notu. Teslim kontrol listesi (aşağıda) iki kişi tarafından tek tek işaretlenir. | G14-S3 | (aynı kontrol) Teslim platformuna yükleme. |

---

## Video senaryosu (10–12 dakika)

Hazırlık: Ekranda sekmeler sırasıyla → (1) MySQL Workbench, (2) tarayıcı `localhost:5173`, (3) Mailpit `localhost:8025`, (4) Postman, (5) backend konsolu (font büyük), (6) GitHub repo.

| Sahne | Süre | Kim | Ne gösterilir (tam adımlar) |
|---|---|---|---|
| 1. Giriş | 0:30 | İlhan | Ekip, proje amacı, mimari: React → Spring Boot (JWT) → MySQL (trigger/SP/view). ER diyagramı ekranda. |
| 2. Ortam ve DB nesneleri | 1:00 | Sercan | `./database/reset_db.sh otel_db` çıktısı; Workbench'te 13 tablo; `SHOW TRIGGERS` (14), `SHOW PROCEDURE STATUS WHERE Db='otel_db'` (6), view listesi (4). Seed sayıları: 20 oda / 50 misafir / 200 rezervasyon. |
| 3. Çakışma trigger'ı (DB) | 1:15 | Sercan | Workbench: `INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi) VALUES (10, 1, CURDATE()+INTERVAL 1 DAY, CURDATE()+INTERVAL 3 DAY, 1);` → `Error 50001 ERR_CAKISMA`. Bitişik tarih (`+2→+4`) → başarılı. Bu kaydı `UPDATE … giris_tarihi = CURDATE()+INTERVAL 1 DAY` → yine 50001 (UPDATE koruması). İptal edip aynı aralığa yeni kayıt → başarılı (IPTAL hariç tutulur). |
| 4. Çakışma (uygulama) + log trigger'ı | 1:00 | İlhan | `misafir01` ile giriş → oda ara → rezervasyon yap (201). Aynı odaya çakışan rezervasyon → kırmızı toast "Seçilen oda bu tarihlerde dolu." + konsolda `event=DB_RULE_BLOCKED errno=50001`. Workbench: `SELECT * FROM islem_log ORDER BY id DESC LIMIT 5;` → INSERT satırları JSON ile. |
| 5. Onay + e-posta (ek puan) | 0:45 | İlhan | `resepsiyon1` ile giriş → Rezervasyonlar → BEKLEMEDE kaydı "Onayla" → Mailpit'te "Rezervasyonunuz onaylandı" e-postası açılır. |
| 6. Check-in + oda trigger'ı | 0:45 | Sercan | Bugün → Girişler → oda 101 "Check-in" → Oda Durumu sayfasında 101 kırmızı (DOLU). Workbench: `SELECT durum FROM oda WHERE oda_no='101';` |
| 7a. ROLLBACK – SQL kanıtı | 1:15 | İlhan | Workbench'te `database/demo/video_rollback_demo.sql` adım adım (aşağıda): transaction içinde oda TEMIZLIKTE görünür → `ROLLBACK` → DOLU'ya döner. Ardından `CALL sp_checkout(<k>, 1, 100.00, 'NAKIT', @o);` → `Error 50042`, sonraki SELECT'lerde hiçbir şey değişmemiş. |
| 7b. ROLLBACK – uygulama | 1:15 | İlhan | Bugün → Çıkışlar → oda 105 → Konaklama sayfası: "Kahvaltı ×2" ekle → hesap güncellenir → tutarı **100** yapıp Check-out → 409 "Ödeme tutarı kalan borca eşit değil." Konsolda `TX_BEGIN … TX_ROLLBACK errno=50042`. Oda Durumu'nda 105 hâlâ DOLU; hesapta "Ödenen 0,00 ₺". Doğru tutarla check-out → başarılı, 105 sarı (TEMIZLIKTE), konsolda `TX_COMMIT`. Temizlik kaydı (Fatma Şahin, TAMAMLANDI) → 105 yeşil (BOS). |
| 8. SP'ler ve rapor (ek puan) | 1:00 | Sercan | Boş oda araması (sp_bos_odalar) yılbaşı sezonuna taşan tarihle → fiyat farkı (gece bazlı sezon). `yonetici` ile giriş → Raporlar → doluluk ve gelir grafikleri (sp_aylik_rapor). Sezon fiyatı ekranında çakışan sezon denemesi → 409. |
| 9. Yetki ve API testleri | 1:00 | Sercan | Postman: tokensiz `GET /api/odalar/durum` → 401; misafir token'ıyla `GET /api/admin/raporlar/aylik?yil=…` → 403. Swagger UI → Authorize → bir istek. Newman/Collection Runner koşusu → tüm testler yeşil. |
| 10. İndeks performansı | 0:45 | Sercan | `docs/benchmark-sonuclari.md` tablosu (500 bin satırda ≈1600×) + otel_db'de `EXPLAIN` `ALL → ref`. |
| 11. Kapanış | 0:30 | İlhan | GitHub: klasör yapısı, branch/commit geçmişi, tag'ler; `./mvnw verify` yeşil özeti. |

**`database/demo/video_rollback_demo.sql` (Sercan, G03-S2):**
```sql
SET NAMES utf8mb4;
USE otel_db;
-- Oda 105'in açık konaklamasını bul
SELECT konaklama_id INTO @k FROM v_bugun_giris_cikis WHERE hareket = 'CIKIS' AND oda_no = '105';
-- ÖNCE
SELECT k.id, k.cikis_zamani, o.durum AS oda_durum, r.durum AS rez_durum,
       (SELECT COUNT(*) FROM odeme WHERE konaklama_id = @k) AS odeme_sayisi,
       (SELECT COUNT(*) FROM islem_log) AS log_sayisi
  FROM konaklama k JOIN rezervasyon r ON r.id = k.rezervasyon_id JOIN oda o ON o.id = r.oda_id WHERE k.id = @k;
-- A) Elle kanıt: trigger aynı transaction içinde çalışır
START TRANSACTION;
UPDATE konaklama SET cikis_zamani = NOW(), cikis_personel_id = 1 WHERE id = @k;
SELECT o.durum AS tx_icinde_oda FROM oda o WHERE o.oda_no = '105';      -- TEMIZLIKTE
ROLLBACK;
SELECT o.durum AS rollback_sonrasi_oda FROM oda o WHERE o.oda_no = '105'; -- DOLU
-- B) SP içindeki transaction: eksik ödeme → 50042 → ROLLBACK
CALL sp_checkout(@k, 1, 100.00, 'NAKIT', @odeme_id);
-- SONRA (Workbench'te bu satırdan itibaren ayrıca çalıştır): ÖNCE ile birebir aynı olmalı
SELECT k.id, k.cikis_zamani, o.durum AS oda_durum, r.durum AS rez_durum,
       (SELECT COUNT(*) FROM odeme WHERE konaklama_id = @k) AS odeme_sayisi,
       (SELECT COUNT(*) FROM islem_log) AS log_sayisi
  FROM konaklama k JOIN rezervasyon r ON r.id = k.rezervasyon_id JOIN oda o ON o.id = r.oda_id WHERE k.id = @k;
```
Not: Sahne 7a'da oda 105'in ödemesi alınmaz; uygulama demosu (7b) aynı odayla devam eder. Workbench'te "Continue SQL script execution on errors" açık olmalı (Edit › Preferences › SQL Editor).

---

## 100 puan teslim kontrol listesi

### Veritabanı tasarımı, ER, normalizasyon, örnek veri — 30 puan
- [ ] PDF'teki 13 tablonun tamamı var; eşleme tablosu (SPEC §5.1) raporda
- [ ] Her tabloda PK, gerekli FK, UNIQUE ve CHECK kısıtları (SPEC §5.3)
- [ ] `docs/er-diyagrami.png` raporda, kardinalite açıklamalarıyla
- [ ] 3NF kanıt tablosu (SPEC §5.4) raporda; bilinçli kararlar (birim fiyat kopyası, tutarın saklanmaması, `kullanici_adi`) gerekçeli
- [ ] Seed: 20 oda, 50 misafir, 200 rezervasyon (DB-S03 çıktısı raporda); geçmiş/bugün/gelecek dağılımı açıklandı
- [ ] Tek komutla veritabanı kurulumu/sıfırlama: `./database/reset_db.sh otel_db` (README)

### TRIGGER, STORED PROCEDURE, VIEW, TRANSACTION, indeksleme — 25 puan
- [ ] Trigger (1) çakışma: INSERT **ve** UPDATE, IPTAL hariç (DB-T01…T05 çıktıları)
- [ ] Trigger (2) check-in → DOLU, check-out → TEMIZLIKTE (DB-P07, DB-X03)
- [ ] Trigger (3) rezervasyon + ödeme → `islem_log` (DB-T10, DB-X03)
- [ ] SP (1) boş oda, (2) konaklama tutarı (sezon + hizmet, gece bazlı, fallback), (3) aylık doluluk/gelir (DB-P03…P06)
- [ ] View (1) bugün giriş/çıkış, (2) oda durumu + son temizlik (DB-P01, DB-P02)
- [ ] Transaction: `sp_checkout`, başarısızlıkta trigger etkisi dahil ROLLBACK (DB-X01, DB-X02) + videoda gösterildi
- [ ] Eşzamanlılık güvencesi (FOR UPDATE / FOR SHARE) raporda ve `50_concurrency_test.md`'de
- [ ] İndeksler tanımlı (SPEC §5.5) + `docs/benchmark-sonuclari.md` (plan kanıtı + 500 bin satır süre kanıtı)

### Backend API, katmanlı mimari, JWT, yetkilendirme — 20 puan
- [ ] Entity / Repository / Service / Controller (+ dto, dao, security, exception, config) paketleri
- [ ] GET/POST/PUT/PATCH/DELETE uç noktalarının tamamı (SPEC §6.6)
- [ ] JWT giriş + 3 rol; her uç noktada `@PreAuthorize`; `YetkiMatrisiIT` yeşil
- [ ] SP ve view'lar API üzerinden çağrılıyor; §6.3 tablosu raporda ("yalnızca ORM yeterli değil" maddesinin kanıtı)
- [ ] Tek hata formatı; 45000 → 409/400 eşlemesi; `./mvnw verify` yeşil

### Frontend ekranları — 10 puan
- [ ] Misafir: kayıt/giriş, tarih + oda tipine göre arama, rezervasyon, iptal, geçmiş konaklamalar
- [ ] Resepsiyon: günlük giriş/çıkış listesi, check-in/check-out, ek hizmet ekleme, ödeme alma
- [ ] Yönetici: oda, oda tipi, sezon fiyatı, ek hizmet, personel CRUD; aylık doluluk ve gelir raporu
- [ ] Hata mesajları Türkçe ve anlaşılır; yükleniyor/boş durumları var

### Test, video, rapor, GitHub düzeni — 15 puan
- [ ] `postman/` koleksiyon + environment; Newman `failed: 0` çıktısı
- [ ] `docs/openapi.json` + Swagger UI erişimi
- [ ] Videoda: çakışan rezervasyon denemesi, başarısız check-out'ta ROLLBACK, trigger'ların çalışması (SQL + uygulama)
- [ ] Video YouTube'da, link README'de ve raporda
- [ ] `docs/rapor/RAPOR.pdf`: ER, 3NF, DB nesneleri, test senaryoları ve çıktıları, Postman, indeks karşılaştırması
- [ ] GitHub: anlamlı commit geçmişi (Conventional Commits), `main`/`dev`/feature branch'leri, tag'ler, README

### Ek puan — +10
- [ ] Rezervasyon onayında e-posta (Mailpit ekran görüntüsü + videoda Sahne 5)
- [ ] Raporların grafikle gösterimi (Recharts doluluk + gelir; videoda Sahne 8)

### Sunum hazırlığı (tüm puanı etkileyebilir)
- [ ] İki kişi de şu soruları ezbersiz yanıtlayabiliyor: "Trigger neden 1442 hatası vermiyor?", "ROLLBACK trigger'ın yaptığı değişikliği nasıl geri alıyor?", "İki kişi aynı anda aynı odayı ayırtırsa ne olur?", "Neden rezervasyon tutarını tabloda saklamadınız?", "Hangi işlemler ORM, hangileri SP/View ve neden?", "JWT nasıl doğrulanıyor, rol nerede kontrol ediliyor?", "İndeks neden 200 satırda fark yaratmadı?", "Sezon geçişli bir rezervasyonun fiyatı nasıl hesaplanıyor?"
