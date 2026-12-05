# SKILLS.md — Antigravity Davranış ve Kalite Kuralları
**v1.1** · Bu belge, `SPEC.md`'yi uygulayan yapay zekâ ajanının (Antigravity) **nasıl** çalışacağını tanımlar. Ne yapılacağı `SPEC.md`'de, ne zaman yapılacağı `ROADMAP_14_DAYS.md`'dedir.

**Öncelik sırası (çelişkide):** `SPEC.md` > `SKILLS.md` > `ROADMAP_14_DAYS.md` > ajanın kendi tahmini. Ajanın tahmini **hiçbir zaman** bir belgeyi geçersiz kılamaz; belgede karşılığı olmayan bir karar gerekiyorsa ajan durur ve sorar (§1.7).

---

## 1. Modüler ve test güdümlü ilerleme protokolü

### 1.1 Adım (step) kavramı
- İş, `ROADMAP_14_DAYS.md`'deki **adım kimlikleriyle** bölünmüştür: `G<gün>-<I|S><sıra>` (ör. `G05-I2` = 5. gün İlhan'ın 2. adımı, `G07-S1` = 7. gün Sercan'ın 1. adımı).
- Antigravity her oturumda **yalnızca bir adım** kodlar. Bir adım bitmeden (kanıt bloğu üretilip commit atılmadan) ikinci adıma başlamak YASAK.
- Bir adım "bitti" sayılmaz, eğer: derleme hatası, tip hatası, lint hatası, başarısız test veya kanıt bloğunda eksik varsa.

### 1.2 Adım başlatma istemi (insan → ajan, kopyala-yapıştır şablonu)
İlhan/Sercan her adımı Antigravity'ye **bu şablonla** verir:
```
ADIM: G05-I2
SAHİBİ: İlhan
BRANCH: feat/backend-rezervasyon
AMAÇ: SPEC §6.6-B uç noktaları B4, B5, B6 (rezervasyon oluştur/listele/iptal)
İZİNLİ DOSYALAR:
  - backend/src/main/java/com/otel/controller/RezervasyonController.java (yeni)
  - backend/src/main/java/com/otel/service/RezervasyonService.java (yeni)
  - backend/src/main/java/com/otel/dao/ViewDao.java (değişiklik)
  - backend/src/main/java/com/otel/dto/request/RezervasyonOlusturRequest.java (yeni)
  - backend/src/main/java/com/otel/dto/response/RezervasyonDto.java (yeni)
  - backend/src/test/java/com/otel/it/RezervasyonIT.java (yeni)
OKUNACAK BÖLÜMLER: SPEC §1 (K1,K9,K13,K14), §5.6, §6.3, §6.4, §6.6-B; SKILLS tamamı
KABUL TESTİ: ./mvnw -q verify  (RezervasyonIT: çakışma → 409 ERR_CAKISMA dahil yeşil)
```

### 1.3 Zorunlu çalışma döngüsü
Ajan her adımda bu sırayı izler; sırayı atlamak YASAK.
1. **OKU** — "OKUNACAK BÖLÜMLER"i ve izinli dosyaların mevcut hâlini oku.
2. **PLANLA** — Yazmaya başlamadan önce kısa plan ver: oluşturulacak/değişecek dosyalar (yalnızca izinli liste), her dosyada ne olacağı (1 satır), hangi testin neyi kanıtlayacağı. Plan izinli liste dışında dosya gerektiriyorsa **dur ve sor** (§1.6).
3. **TEST ÖNCE** — Kabul testi yoksa önce testi yaz ve **kırmızı** olduğunu göster (uygulama yokken başarısız olmalı). SQL adımlarında beklenen çıktı `SPEC §5.10` tablosudur.
4. **YAZ** — Kodu yaz. Fonksiyonlar eksiksiz; yer tutucu yok (§2.1).
5. **DERLE + TEST** — Adımın kabul testini çalıştır, sonra **regresyon paketini** (§1.5) çalıştır.
6. **KANIT** — §1.4 formatında kanıt bloğu üret (komutların **gerçek** çıktısı; uydurma/özet çıktı YASAK).
7. **COMMIT** — §4.2 formatında tek commit. Push yalnızca kendi `feat/*` branch'ine.
8. **DUR** — Bir sonraki adıma kendiliğinden geçme. Kullanıcıya "G05-I2 tamamlandı, kanıt yukarıda" de ve bekle.

### 1.4 Kanıt bloğu formatı (her adımın sonunda zorunlu)
````
## KANIT — G05-I2
Branch: feat/backend-rezervasyon   Commit: 3f2a9c1
Değişen dosyalar (git diff --stat):
  <gerçek çıktı>
Kabul testi:
  $ ./mvnw -q verify -Dit.test=RezervasyonIT
  <gerçek çıktının son 30 satırı; "Tests run: X, Failures: 0, Errors: 0, Skipped: 0" satırı görünmeli>
Regresyon:
  $ ./mvnw -q verify            → Tests run: N, Failures: 0, Errors: 0, Skipped: 0
  $ (SQL) 20_trigger_test.sql   → tüm DB-T beklenenlerle aynı  (yalnız DB adımlarında)
  $ (FE)  npm run check         → 0 hata                      (yalnız frontend adımlarında)
Manuel doğrulama (varsa curl):
  $ curl -s -X POST localhost:8080/api/rezervasyonlar -H "Authorization: Bearer $T" -H "Content-Type: application/json" -d '{...}'
  <gerçek JSON yanıt>
SPEC uyumu: B4 ✔ B5 ✔ B6 ✔ (alan adları §6.6 ile birebir)
Açık konu: yok   |   veya: "<SPEC'te karşılığı olmayan durum> — karar bekliyor"
````

### 1.5 Sıfır regresyon kuralı
Her adımın sonunda, **o adımla ilgisi olmasa bile**, katmanın tüm testleri çalıştırılır:

| Katman | Regresyon komutu | Geçme koşulu |
|---|---|---|
| DB | `./database/reset_db.sh otel_db` → `database/tests/10…40` dosyalarını sırayla çalıştır | Çıktılar SPEC §5.10 tablosuyla birebir |
| Backend | `cd backend && ./mvnw -q verify` | `Failures: 0, Errors: 0, Skipped: 0` |
| Frontend | `cd frontend && npm run check` (= `tsc --noEmit && eslint . && vite build`) | 0 hata, 0 uyarı |
| API (G11 sonrası) | `npx newman run postman/Otel.postman_collection.json -e postman/Otel.local.postman_environment.json` | `failed: 0` |

**Kesin yasaklar:**
- Kırmızı testi geçirmek için testi silmek, `@Disabled`/`@Ignore` eklemek, `it.skip`, beklenen değeri gevşetmek (`assertTrue(true)`, durum kodunu `is4xxClientError()`'a genişletmek vb.) YASAK. Test yanlışsa ajan bunu açıkça söyler ve SPEC referansıyla gerekçelendirir; düzeltmeyi insan onaylar.
- Önceden yeşil olan bir test kırmızıya dönerse adım **başarısız**dır; ajan önce regresyonu düzeltir, yeni iş yapmaz.
- `-DskipTests`, `-Dmaven.test.skip`, `--no-verify` YASAK.

### 1.6 Dosya ve kapsam kilidi
- Ajan yalnızca adım isteminde "İZİNLİ DOSYALAR" listesindeki dosyaları oluşturur/değiştirir.
- Liste dışı bir dosyaya ihtiyaç duyulursa: **dur**, dosyanın yolunu ve gerekçesini yaz, onay bekle. Onaysız dokunmak YASAK.
- Dokunulmayan dosyalarda biçim değişikliği (reformat, import sıralama, boşluk) YASAK; diff yalnızca adımın amacını içerir.
- `SPEC.md`, `SKILLS.md`, `ROADMAP_14_DAYS.md`, `database/reset_db.sh`, `pom.xml`, `package.json` **ortak/kilitli** dosyalardır; ajan bunları ancak adım istemi açıkça izin verirse değiştirir (§4.3).
- `odev1/**` klasörü **KESİNLİKLE DOKUNULMAZ** (salt okunur). Ajan hiçbir koşulda bu klasördeki dosyaları değiştiremez, taşıyamaz veya silemez.
- SPEC §2 dışında bağımlılık (Maven/npm paketi) eklemek YASAK. Eksik bir paket gerekiyorsa dur ve sor.
- Kapsam büyütme YASAK: istenmeyen "iyileştirme", ekstra uç nokta, ekstra alan, ekstra sayfa, ekstra animasyon eklenmez.

### 1.7 Durma (dur-ve-sor) koşulları
Ajan şu durumlarda kod yazmayı bırakır ve soruyu net biçimde sorar:
1. SPEC'te karşılığı olmayan bir iş kuralı/alan/uç nokta gerekiyorsa.
2. SPEC ile mevcut kod çelişiyorsa (hangisi doğru, insan karar verir).
3. İzinli dosya listesi yetersizse.
4. Aynı test 3 deneme sonunda hâlâ kırmızıysa (deneme döngüsüne girmek YASAK; hatayı, denenenleri ve hipotezi raporla).
5. Bir komut ortam nedeniyle çalışmıyorsa (MySQL servisi kapalı, port dolu, JDK yok): ortamı "düzeltmek" için sistem ayarı/global kurulum YASAK; durumu bildir.
6. Geri alınamaz bir işlem gerekiyorsa (`otel_db`/`otel_db_test` dışı veri silme, `git push --force`, `odev1/` üzerinde işlem).

### 1.8 Doğrulama komutları kataloğu
```bash
# --- DB ---
./database/reset_db.sh otel_db
mysql -uotel_app -potel_app123 --force -t --default-character-set=utf8mb4 otel_db < database/tests/20_trigger_test.sql

# --- Backend ---
cd backend
./mvnw -q verify                                    # unit + entegrasyon (yerel otel_db_test; MySQL açık olmalı)
./mvnw -q test -Dtest=SqlErrorTranslatorTest        # tek unit test
./mvnw -q verify -Dit.test=CheckoutIT               # tek entegrasyon testi
./mvnw spring-boot:run                              # elle doğrulama için
# token al:
T=$(curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
     -d '{"kullaniciAdi":"resepsiyon1","sifre":"Sifre123!"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s localhost:8080/api/resepsiyon/bugun -H "Authorization: Bearer $T"

# --- Frontend ---
cd frontend
npm ci
npm run check                                       # tsc --noEmit && eslint . && vite build
npm run dev                                         # http://localhost:5173

# --- API koleksiyonu ---
npx newman run postman/Otel.postman_collection.json -e postman/Otel.local.postman_environment.json
```
Windows'ta komutlar **Git Bash** içinde çalıştırılır (PowerShell'de `<` yönlendirmesi farklı çalışır). `./mvnw` yerine `mvnw.cmd` kullanılmaz.

### 1.9 Test yerleşimi (backend)
```
backend/src/test/java/com/otel/
├── unit/   SqlErrorTranslatorTest, JwtServiceTest, RezervasyonServiceTest (Mockito; iş kuralları K13/K14/K15)
└── it/     AbstractIT (ortak yerel otel_db_test), AuthIT, MusaitlikIT, RezervasyonIT, ResepsiyonIT, CheckoutIT, AdminIT, YetkiMatrisiIT, RaporIT
```
- `*Test` → Surefire (unit), `*IT` → Failsafe (entegrasyon). `pom.xml`'de `maven-failsafe-plugin` `integration-test` + `verify` hedefleriyle bağlanır.
- `AbstractIT`: Testcontainers **kullanılmaz**. `application-test.yml` yerel `jdbc:mysql://localhost:3306/otel_db_test?connectionTimeZone=SERVER&characterEncoding=UTF-8&useSSL=false&allowPublicKeyRetrieval=true` bağlantısını ve `app.mail.enabled=false` ayarını kullanır. `AbstractIT` içindeki tek seferlik statik/başlatma bloğu, test paketi başlamadan önce `ProcessBuilder` ile `../database/reset_db.sh otel_db_test` betiğini bir kez çalıştırarak taze test şeması kurar. `otel_db` (geliştirme veritabanı) testlerden etkilenmez.
- Testler seed'e bağımlı id'leri sabit kodlamaz; "bugünkü çıkış" gibi kayıtları view'lardan sorgulayarak bulur (`SELECT konaklama_id FROM v_bugun_giris_cikis WHERE hareket='CIKIS' AND oda_no='105'`).
- Veriyi değiştiren her IT test sınıfı, kendi ihtiyacını kendi oluşturur ve diğer testlerin kullandığı "bugün" kayıtlarını bozmaz: CheckoutIT yalnız oda **105**'i, ResepsiyonIT check-in için yalnız oda **101**'i kullanır; RezervasyonIT yeni rezervasyonları yalnız `CURDATE()+60` sonrasına yapar.

**Zorunlu entegrasyon test vakaları (minimum):**
| Test | Kanıtladığı |
|---|---|
| AuthIT | register 201; aynı kullanıcı adı 409 ERR_TEKRAR_KAYIT; 17 yaş 400; login 200 + token; yanlış şifre 401 ERR_KIMLIK |
| YetkiMatrisiIT | Parametrik: her uç nokta × {token yok, MISAFIR, RESEPSIYON, YONETICI} → SPEC §6.6 rol sütunuyla birebir 401/403/2xx |
| MusaitlikIT | B2 sonucu `sp_bos_odalar` ile aynı oda kümesi; `cikis<=giris` → 400 ERR_GECERSIZ_TARIH |
| RezervasyonIT | B4 201; çakışan B4 → **409 ERR_CAKISMA**; kapasite → 400 ERR_KAPASITE_ASIMI; geçmiş tarih → 400; başkasının rezervasyonunu iptal → 403; iptal → `islem_log`'da UPDATE satırı |
| ResepsiyonIT | C1 4 GIRIS + 4 CIKIS; C4 onay → durum ONAYLI; C5 check-in → C10'da oda 101 DOLU; tekrar C5 → 409 ERR_ZATEN_CHECKIN |
| CheckoutIT | C9 yanlış tutar → **409 ERR_ODEME_TUTARI** ve ardından: oda DOLU, C8 `odenen=0`, `islem_log` sayısı değişmemiş (**ROLLBACK kanıtı**); doğru tutar → 200, oda TEMIZLIKTE, rezervasyon TAMAMLANDI; tekrar → 409 **ERR_ZATEN_CHECKOUT**; sonra C7 → 409 ERR_KONAKLAMA_KAPALI |
| AdminIT | D4 çakışan sezon → 409 ERR_SEZON_CAKISMA; kullanılan ek hizmeti sil → 409 ERR_KAYIT_KULLANIMDA; D3 DOLU odaya BAKIMDA → 409 ERR_DURUM_GECISI |
| RaporIT | D7 12 eleman; `dolulukOrani` 0–100 |

---

## 2. Kodlama ve mimari kurallar

### 2.1 Eksiksizlik
- `TODO`, `FIXME`, `XXX`, `// implement`, `throw new UnsupportedOperationException()`, boş metot gövdesi, `return null; // later`, `...` ile kısaltılmış kod **YASAK**. Repo genelinde `grep -rnE "TODO|FIXME|XXX" backend/src frontend/src database` her zaman boş döner (her adımın kanıtında çalıştırılır).
- Boş `catch` bloğu YASAK. Yakalanan her istisna ya yeniden fırlatılır ya da §3'e göre loglanıp anlamlı bir sonuca dönüştürülür.
- `System.out.println`, `printStackTrace`, `console.log` (frontend'de) YASAK; yalnız SLF4J / (FE'de) hiç log.
- Ölü kod, yorum satırına alınmış kod, kullanılmayan import/değişken YASAK.

### 2.2 Katman sorumlulukları (backend)
| Katman | Yapar | YAPMAZ |
|---|---|---|
| `controller` | `@Valid` ile DTO doğrulama, `@AuthenticationPrincipal` alma, **tek** servis metodu çağırma, `ResponseEntity` döndürme, `@PreAuthorize`, `@Operation` | İş kuralı, `if` ile durum kontrolü, repository/DAO çağrısı, try/catch, entity kullanımı |
| `service` | İş kuralları (K13, K14, K15, sahiplik), transaction sınırları, DTO↔entity eşlemesi (mapper aracılığıyla), event yayımlama | HTTP kavramları (`ResponseEntity`, `HttpServletRequest`), SQL string'i |
| `repository` | Spring Data JPA arayüzleri, türetilmiş sorgu metotları, gerekirse JPQL `@Query` | Native SQL ile SP/View çağrısı |
| `dao` | SP/View/fonksiyon çağrıları (`JdbcTemplate`, `SimpleJdbcCall`), `RowMapper`'lar | İş kuralı |
| `dto` | Java `record`; request'lerde Bean Validation anotasyonları | Entity referansı |
| `entity` | JPA eşlemesi | İş mantığı, Jackson anotasyonu |

Controller metodu en fazla ~10 satırdır. Örnek doğru biçim:
```java
@PostMapping("/{id}/checkout")
@PreAuthorize("hasAnyRole('RESEPSIYON','YONETICI')")
@Operation(summary = "Check-out (sp_checkout transaction)")
public ResponseEntity<CheckoutDto> checkout(@PathVariable Integer id,
                                            @Valid @RequestBody CheckoutRequest req,
                                            @AuthenticationPrincipal AppPrincipal user) {
    return ResponseEntity.ok(konaklamaService.checkout(id, req, user));
}
```

### 2.3 Veri erişimi
- SPEC §6.3 tablosunda **SP/View/Function** olarak işaretli bir işlemi JPA (repository, JPQL, Criteria, entity yükleyip Java'da hesaplama) ile yapmak **YASAK**. Örnekler: boş oda araması Java'da filtreyle; toplam tutar Java'da toplayarak; bugünkü girişler `findByGirisTarihi(LocalDate.now())` ile → hepsi YASAK.
- Çakışma, kapasite, bakım, sezon çakışması, kapalı konaklama kontrollerini Java'da **tekrar** yazmak YASAK (tek doğruluk kaynağı trigger'dır; Java yalnız hatayı eşler).
- `@Procedure`, `EntityManager.createStoredProcedureQuery` YASAK; SPEC §6.3'teki JdbcTemplate/SimpleJdbcCall kalıpları kullanılır.
- SQL string'leri `dao` sınıflarında `private static final String` sabitleridir; parametreler **yalnız** `?` ile bağlanır. String birleştirmeyle SQL kurmak YASAK (SQL injection). Tek istisna yok.
- `@Transactional` kuralları:
  - Birden çok JPA yazması içeren servis metotları (`register`, personel+hesap oluşturma) `@Transactional`.
  - Okuma metotları `@Transactional(readOnly = true)` veya hiç (DAO okumaları).
  - `sp_checkin`/`sp_checkout` çağıran metotlar `@Transactional(propagation = Propagation.NOT_SUPPORTED)`; bu sınıflarda sınıf seviyesi `@Transactional` YASAK (SPEC §5.8).
  - `@Transactional` yalnız `public` servis metotlarında; aynı sınıf içinden self-invocation ile çağrılan metotta transaction beklemek YASAK.

### 2.4 DTO zorunluluğu
- Controller'lar yalnız `dto.response` record'larını döner. `@Entity` sınıfı, `Page<Entity>`, `Map<String,Object>` dönmek YASAK.
- JSON alan adları SPEC §6.6 ile **birebir** aynıdır (record bileşen adları = JSON anahtarları; `@JsonProperty` ile yeniden adlandırma gerekirse yalnız SPEC'teki ada eşlemek için).
- Para alanları `BigDecimal` (asla `double`/`float`), tarihler `LocalDate`, zaman `LocalDateTime`.
- `IslemLogDto.eskiDeger/yeniDeger` tipi `com.fasterxml.jackson.databind.JsonNode` (DB'den gelen JSON string `ObjectMapper.readTree` ile çevrilir; string olarak dönmek YASAK).

### 2.5 Hata eşleme kuralı (`SQLSTATE '45000'` → HTTP)
- Tek merkez: `@RestControllerAdvice GlobalExceptionHandler`. Controller veya serviste `try/catch` ile HTTP kodu üretmek YASAK.
- `ErrorCode` enum'u SPEC §5.6'nın birebir kopyasıdır: `ERR_CAKISMA(50001, HttpStatus.CONFLICT, "Seçilen oda bu tarihlerde dolu.")` … + errno'suz Java kodları (`ERR_DOGRULAMA`, `ERR_KIMLIK`, `ERR_YETKISIZ`, `ERR_BULUNAMADI`, `ERR_IPTAL_EDILEMEZ`, `ERR_DURUM_GECISI`, `ERR_TEKRAR_KAYIT`, `ERR_KAYIT_KULLANIMDA`, `ERR_GECERSIZ_REFERANS`, `ERR_KISIT_IHLALI`, `ERR_DEGER_COK_UZUN`, `ERR_SUNUCU`). `static Optional<ErrorCode> fromErrno(int)` metodu vardır.
- `SqlErrorTranslator` referans algoritması (ZORUNLU davranış):
```java
public Optional<TranslatedError> translate(Throwable ex) {
    for (Throwable t = ex; t != null; t = t.getCause()) {
        if (t instanceof SQLException sql) {
            int errno = sql.getErrorCode();
            String msg = sql.getMessage() == null ? "" : sql.getMessage();
            String detay = msg.contains(": ") ? msg.substring(msg.indexOf(": ") + 2) : msg;
            if ("45000".equals(sql.getSQLState())) {
                return ErrorCode.fromErrno(errno).map(c -> new TranslatedError(c, detay));
            }
            return switch (errno) {
                case 1062 -> Optional.of(new TranslatedError(ErrorCode.ERR_TEKRAR_KAYIT, null));
                case 1451 -> Optional.of(new TranslatedError(ErrorCode.ERR_KAYIT_KULLANIMDA, null));
                case 1452 -> Optional.of(new TranslatedError(ErrorCode.ERR_GECERSIZ_REFERANS, null));
                case 3819 -> Optional.of(new TranslatedError(ErrorCode.ERR_KISIT_IHLALI, null));
                case 1406 -> Optional.of(new TranslatedError(ErrorCode.ERR_DEGER_COK_UZUN, null));
                default   -> Optional.empty();
            };
        }
    }
    return Optional.empty();
}
```
- Handler, `DataAccessException`, `JpaSystemException`, `jakarta.persistence.PersistenceException` ve `org.hibernate.JDBCException` için bu çevirmeni çağırır; sonuç boşsa 500 ERR_SUNUCU. 45000 eşlemesi her zaman `event=DB_RULE_BLOCKED` WARN logu üretir (§3.3).
- `SqlErrorTranslatorTest` her errno için (18 iş kodu + 5 MySQL kodu + bilinmeyen 45000 errno + iç içe sarılmış istisna) birer vaka içerir.
- Frontend, hata mesajını `ApiError.mesaj`'dan gösterir; `kod`'a göre özel davranış yalnız şunlarda: `ERR_KIMLIK` → çıkış yap ve `/giris`'e yönlendir; `ERR_DOGRULAMA` → `alanHatalari`'nı form alanlarının altına yaz; diğerleri → toast.

### 2.6 SQL kuralları
- Her dosya `SET NAMES utf8mb4;` ile başlar; gövdeli nesneler `DELIMITER $$` içinde.
- Trigger kendi tablosunu değiştirmez (hata 1442); trigger/trigger'dan çağrılan SP içinde `START TRANSACTION`, `COMMIT`, `ROLLBACK`, result set YASAK.
- `CURRENT_USER()` trigger içinde YASAK (`USER()` kullan). `RAND()`, `UUID()` seed'de YASAK.
- İş kuralı hatası yalnız `SIGNAL SQLSTATE '45000' SET MYSQL_ERRNO = <SPEC §5.6>, MESSAGE_TEXT = '<ERR_KOD>: <ascii>'`. Katalogda olmayan errno kullanmak YASAK; yeni kod gerekiyorsa önce SPEC §5.6 güncellenir.
- Ek A–E'deki referans SQL'den sapma (sütun adı, sıra, imza, errno) YASAK.
- `SELECT *` yalnız view okumalarında ve testlerde; tablo okumalarında sütunlar açık yazılır.

### 2.7 Frontend kuralları
- TypeScript `strict: true`; `any`, `as any`, `@ts-ignore`, `@ts-expect-error` YASAK.
- Tüm tipler `src/api/types.ts`'ten; bileşen içinde API tipi yeniden tanımlamak YASAK.
- Tüm HTTP çağrıları `src/api/endpoints.ts` fonksiyonları üzerinden ve TanStack Query (`useQuery`/`useMutation`) ile. Bileşen içinde doğrudan `axios`/`fetch` YASAK. Mutasyon sonrası ilgili query anahtarları `invalidateQueries` ile yenilenir.
- Fiyat, gece sayısı, doluluk oranı gibi değerler frontend'de **hesaplanmaz**; backend'den geldiği gibi gösterilir (biçimlendirme hariç: `lib/format.ts`).
- Rol kontrolü `ProtectedRoute` ile; rol bazlı gizleme yalnız UX içindir, güvenlik backend'dedir.
- Stil yalnız Tailwind sınıfları; ayrı `.css` dosyası yalnız `src/index.css` (Tailwind direktifleri). Satır içi `style={{}}` yalnız Recharts için.
- `package.json` scriptleri: `"dev": "vite"`, `"build": "vite build"`, `"lint": "eslint ."`, `"typecheck": "tsc --noEmit"`, `"check": "tsc --noEmit && eslint . && vite build"`.
- MSW handler'ları her yeni uç nokta tipiyle birlikte (aynı adımda) güncellenir; `types.ts` ile uyumsuz fixture derlenmez (fixture'lar tiplidir).

### 2.8 Güvenlik kuralları
- Şifre, `sifre_hash`, JWT token, JWT secret hiçbir log satırında, hata yanıtında veya DTO'da yer almaz.
- `misafirId`/`personelId` istek gövdesinden/parametresinden alınmaz; principal'dan alınır (SPEC §6.5). Tek istisna: C11'deki `personelId` (temizliği yapan kat görevlisi; işlemi yapan kullanıcı değil).
- Her controller metodunda `@PreAuthorize` vardır; eksikse YetkiMatrisiIT kırmızı olmalıdır.

---

## 3. Yapısal loglama standardı (SLF4J + Logback)

### 3.1 `logback-spring.xml`
```xml
<configuration>
  <property name="PATTERN"
            value="%d{yyyy-MM-dd'T'HH:mm:ss.SSS} %-5level [%thread] [trace=%X{traceId:-none}] [user=%X{user:-anon}] [rol=%X{rol:--}] %logger{30} - %msg%n"/>
  <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
    <encoder><pattern>${PATTERN}</pattern><charset>UTF-8</charset></encoder>
  </appender>
  <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <file>logs/otel.log</file>
    <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
      <fileNamePattern>logs/otel.%d{yyyy-MM-dd}.log</fileNamePattern>
      <maxHistory>7</maxHistory>
    </rollingPolicy>
    <encoder><pattern>${PATTERN}</pattern><charset>UTF-8</charset></encoder>
  </appender>
  <logger name="com.otel" level="INFO"/>
  <logger name="org.hibernate.SQL" level="WARN"/>
  <root level="INFO">
    <appender-ref ref="CONSOLE"/>
    <appender-ref ref="FILE"/>
  </root>
</configuration>
```
`logs/` klasörü `.gitignore`'dadır.

### 3.2 MDC
- `RequestIdFilter` (`OncePerRequestFilter`, en yüksek öncelik): `X-Request-Id` başlığı varsa onu, yoksa `UUID`'nin ilk 8 karakterini `traceId` olarak MDC'ye koyar ve yanıta `X-Request-Id` başlığı olarak ekler; `finally` içinde `MDC.clear()`.
- `JwtAuthFilter`, doğrulanmış kullanıcı için MDC'ye `user` (= kullanıcı adı) ve `rol` ekler.
- `@Async` mail dinleyicisinde MDC, `AsyncConfig`'teki `TaskDecorator` ile kopyalanır.

### 3.3 Mesaj biçimi ve olay kataloğu
Her iş logu **`event=<OLAY> anahtar=değer ...`** biçimindedir (boşlukla ayrılmış, değerlerde boşluk varsa çift tırnak). Serbest metin log YASAK.

| Olay | Seviye | Nerede | Zorunlu alanlar | Örnek |
|---|---|---|---|---|
| `REQ_DONE` | INFO | RequestIdFilter (yanıt sonrası) | method, path, status, ms | `event=REQ_DONE method=POST path=/api/rezervasyonlar status=409 ms=38` |
| `TX_BEGIN` | INFO | SP transaction'ı veya `@Transactional` yazma öncesi | op, ilgili id'ler | `event=TX_BEGIN op=checkout konaklamaId=34 personelId=1 tutar=100.00 odemeTuru=NAKIT` |
| `TX_COMMIT` | INFO | başarı sonrası | op, sonuç id'leri, ms | `event=TX_COMMIT op=checkout konaklamaId=34 odemeId=130 ms=21` |
| `TX_ROLLBACK` | WARN | hata yakalandığında (DB tarafında ROLLBACK yapılmışken) | op, errno, kod, ms | `event=TX_ROLLBACK op=checkout konaklamaId=34 errno=50042 kod=ERR_ODEME_TUTARI ms=17` |
| `DB_RULE_BLOCKED` | WARN | GlobalExceptionHandler (45000) | errno, kod, path, detay | `event=DB_RULE_BLOCKED errno=50001 kod=ERR_CAKISMA path=/api/rezervasyonlar detay="oda bu tarihlerde dolu (cakisan rezervasyon #8)"` |
| `DB_CONSTRAINT` | WARN | GlobalExceptionHandler (1062/1451/1452/3819/1406) | errno, kod, path | `event=DB_CONSTRAINT errno=1451 kod=ERR_KAYIT_KULLANIMDA path=/api/admin/ek-hizmetler/1` |
| `VALIDATION_FAILED` | INFO | GlobalExceptionHandler (400 doğrulama) | path, alanlar | `event=VALIDATION_FAILED path=/api/auth/register alanlar=dogumTarihi,telefon` |
| `AUTH_LOGIN_OK` | INFO | AuthService | kullaniciAdi, rol | `event=AUTH_LOGIN_OK kullaniciAdi=resepsiyon1 rol=RESEPSIYON` |
| `AUTH_LOGIN_FAILED` | WARN | AuthService | kullaniciAdi | `event=AUTH_LOGIN_FAILED kullaniciAdi=resepsiyon1` |
| `JWT_REJECTED` | WARN | JwtAuthFilter / RestAuthEntryPoint (401) | path, sebep (`YOK`/`GECERSIZ`/`SURESI_DOLMUS`) | `event=JWT_REJECTED path=/api/odalar/durum sebep=SURESI_DOLMUS` |
| `ACCESS_DENIED` | WARN | RestAccessDeniedHandler + servis sahiplik kontrolü (403) | path, user, rol, gerekli (varsa) | `event=ACCESS_DENIED path=/api/admin/odalar user=misafir01 rol=MISAFIR` |
| `MAIL_SENT` | INFO | MailService | rezervasyonId, alici (maskeli) | `event=MAIL_SENT rezervasyonId=203 alici=m***@ornek.com` |
| `MAIL_FAILED` | ERROR | MailService | rezervasyonId, hata sınıfı | `event=MAIL_FAILED rezervasyonId=203 hata=MailSendException` |
| `UNEXPECTED_ERROR` | ERROR | GlobalExceptionHandler (500) | path + **stack trace** (yalnız burada) | `event=UNEXPECTED_ERROR path=/api/... ` + stack |

**TX olayları nereden üretilir:** `sp_checkin` ve `sp_checkout` çağıran servis metotları `TX_BEGIN`'i çağrı öncesi, `TX_COMMIT`'i başarılı dönüşte, `TX_ROLLBACK`'i `DataAccessException` yakalanıp `SqlErrorTranslator` ile çözüldükten sonra (ve istisnayı **yeniden fırlatarak**) üretir. JPA `@Transactional` yazmaları (register, personel+hesap) için `TransactionSynchronizationManager.registerSynchronization(...)` ile `afterCompletion(status)` içinde `TX_COMMIT`/`TX_ROLLBACK` yazan `TxLogger` bileşeni kullanılır. Böylece videoda konsol, ROLLBACK'i ayrıca kanıtlar.

**Maskeleme:** e-posta `ilk harf + *** + @domain`; kimlik no son 3 hane dışında `*`; telefon son 4 hane dışında `*`. Token/şifre hiçbir biçimde loglanmaz.

---

## 4. Git ve 2 kişilik ekip disiplini

### 4.1 Branch yapısı
| Branch | Amaç | Kim yazar | Kural |
|---|---|---|---|
| `main` | Teslim edilecek kararlı sürüm | yalnız faz sonu merge (İlhan) | Doğrudan commit YASAK; yalnız `dev`'den PR; her merge'de tag (`v0.1-db`, `v0.2-akislar`, `v0.3-tam`, `v1.0-teslim`) |
| `dev` | Entegrasyon | PR merge | Doğrudan commit YASAK; her merge sonrası regresyon yeşil olmalı |
| `feat/db-<konu>` | DB işleri | sahibine göre (§4.3) | ör. `feat/db-schema`, `feat/db-seed-views` |
| `feat/backend-<konu>` | Backend | İlhan | ör. `feat/backend-security`, `feat/backend-checkout` |
| `feat/frontend-<konu>` | Frontend | Sercan | ör. `feat/frontend-misafir`, `feat/frontend-raporlar` |
| `fix/<konu>` | Entegrasyon hataları | hatayı bulan değil, **dosya sahibi** | ör. `fix/checkout-tutar-yuvarlama` |
| `docs/<konu>` | Rapor, ER, benchmark | sahibine göre | ör. `docs/benchmark` |

Branch'ler `dev`'den açılır, işi bitince silinir. Bir feature branch'i en fazla 2 gün yaşar.

### 4.2 Commit mesaj standardı (Conventional Commits, Türkçe)
```
<tip>(<kapsam>): <emir kipinde kısa özet, ≤ 72 karakter>

Adım: G07-I1
- ne yapıldı (madde)
- hangi test eklendi/geçti
Refs: SPEC §5.8, §6.6-C9
```
- `tip`: `feat` (yeni işlev), `fix` (hata), `test` (yalnız test), `docs`, `refactor` (davranış değişmez), `chore` (yapılandırma/bağımlılık), `perf`.
- `kapsam`: `db`, `backend`, `frontend`, `postman`, `docs`, `infra`.
- Örnekler: `feat(db): rezervasyon çakışma trigger'larını ekle` · `feat(backend): sp_checkout ile check-out uç noktasını ekle` · `test(backend): checkout ROLLBACK entegrasyon testini ekle` · `feat(frontend): aylık doluluk ve gelir grafiklerini ekle` · `fix(frontend): 409 hatasında form durumunu koru`.
- Bir adım = bir commit. "wip", "update", "fix stuff", "son hali" gibi mesajlar YASAK.
- Commit'ten önce `git diff --staged` yalnız izinli dosyaları içermeli.

### 4.3 Dizin sahipliği (çakışmasız çalışma sınırı)
| Yol | Sahip | Diğer kişi |
|---|---|---|
| `backend/**` | **İlhan** | okur; değişiklik gerekiyorsa issue/mesajla ister |
| `database/01_schema.sql`, `02_functions_procedures.sql`, `03_triggers.sql` | **İlhan** | inceler (PR onayı) |
| `database/04_views.sql`, `05_seed.sql`, `tests/**`, `demo/**`, `bench/**` | **Sercan** | inceler (PR onayı) |
| `frontend/**` | **Sercan** | okur |
| `postman/**` | **Sercan** | İlhan negatif test vakası ekleyebilir (aynı gün değil, sırayla) |
| `docs/er-diyagrami.png`, `docs/benchmark-sonuclari.md` | **Sercan** | — |
| `docs/rapor/RAPOR.md` | Ortak: bölüm başlıkları sahiplere bölünür (ROADMAP G12) | — |
| `docs/video-senaryosu.md` | **İlhan** | — |
| `odev1/**` | **Dokunulmaz (Salt Okunur)** | Önceki ödev; kimse ve ajan dokunmaz |
| `SPEC.md`, `SKILLS.md`, `ROADMAP_14_DAYS.md`, `README.md`, `database/reset_db.sh`, `.gitignore` | **Ortak/kilitli** | yalnız iki kişinin onayladığı `docs/spec-*` PR'ı ile değişir |

Kural: Bir kişi diğerinin sahibi olduğu dosyayı değiştirmez. Aynı dosyada iki açık branch olamaz. View sütunu (Sercan) ile DTO (İlhan) arasındaki bağ SPEC §5.7.5 + §6.6 ile sabittir; view sütunu değişecekse önce SPEC değişir.

### 4.4 SPEC değişiklik protokolü
1. İhtiyaç sahibi `docs/spec-<konu>` branch'i açar, yalnız SPEC.md'yi değiştirir; PR açıklamasında: neden, etkilenen bölümler, etkilenen dosyalar (backend/frontend/db).
2. Diğer kişi onaylar → merge → iki taraf da etkilenen kodu kendi branch'inde günceller.
3. SPEC sürümü başlıkta artırılır (`v1.0` → `v1.1`) ve belgenin sonuna değişiklik notu eklenir.
4. Antigravity SPEC'i hiçbir zaman kendi başına değiştirmez.

### 4.5 PR ve senkron ritmi
- Sabah (başlangıç): `git switch dev && git pull`, kendi branch'ini `git rebase dev` ile güncelle (paylaşılan `dev`/`main` üzerinde rebase YASAK; yalnız kendi feature branch'inde).
- Akşam (bitiş): tamamlanan adımlar için PR → diğer kişi en geç ertesi sabah inceler → **squash merge** `dev`'e.
- PR şablonu: Adım ID'leri, kanıt blokları (kopyala), ekran görüntüsü (frontend), "Regresyon: yeşil" onayı.
- `git push --force` YASAK (kendi feature branch'inde rebase sonrası yalnız `--force-with-lease` serbest).
- Merge çakışması çıkarsa dosya sahibi çözer.

### 4.6 `.gitignore` (ZORUNLU içerik)
```
# Java / Maven
backend/target/
backend/logs/
*.class
# Node
frontend/node_modules/
frontend/dist/
frontend/.env.local
# IDE / OS
.idea/
.vscode/
*.iml
.DS_Store
Thumbs.db
# Diğer
logs/
*.log
```
`.env.development` (yalnız `VITE_API_MOCK=true`) commit'lenir; sır içeren hiçbir dosya commit'lenmez. JWT secret'ın varsayılan değeri yalnız yerel geliştirme içindir ve README'de bu not yer alır.

---

## 5. Genel "Bitti" tanımı (her adım için)
- [ ] Yalnız izinli dosyalar değişti
- [ ] Kabul testi yeşil, önce kırmızı olduğu gösterildi (yeni test yazıldıysa)
- [ ] Katman regresyon paketi yeşil (§1.5)
- [ ] `grep -rnE "TODO|FIXME|XXX"` boş
- [ ] JSON alan adları / SQL nesne adları SPEC ile birebir
- [ ] Kanıt bloğu gerçek çıktılarla yazıldı
- [ ] Tek commit, §4.2 formatında, doğru branch'te
- [ ] Ajan durdu ve bir sonraki adım için insan onayını bekliyor
