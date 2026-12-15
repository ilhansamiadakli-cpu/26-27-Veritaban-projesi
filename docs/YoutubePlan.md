# YouTube Tanıtım Videosu Çekim Planı ve Sunum Rehberi

**Proje:** Otel Rezervasyon ve Konaklama Yönetim Sistemi  
**Hedef Süre:** 7 – 9 dakika (akıcı, kesintisiz, 1080p ekran kaydı + sesli anlatım)  
**Yükleme Ayarı:** YouTube — **Liste Dışı (Unlisted)** veya **Herkese Açık (Public)** (linki `README.md` ve `docs/RAPOR.md` içine ekleyeceğiz)

---

## 1. Hocanın PDF Şartnamesinde Senden Özellikle İstediği Şeyler

Ders proje şartnamesinde (`Veritabani_Projesi_Otel_2026-2027.pdf`) videoda ve değerlendirmede **doğrudan puan kazandıran** kritik maddeler şunlardır:

| PDF Maddesi | Videoda Gösterilmesi Zorunlu Kanıt | Puan Etkisi |
|---|---|---|
| **Çakışan rezervasyon engeli (DB Trigger)** | Aynı oda + çakışan tarihlerle ikinci rezervasyon denemesi → **`409 ERR_CAKISMA` (MySQL `50001`)** | 25 + 15 puan |
| **Başarısız check-out'ta `ROLLBACK` (Transaction)** | Eksik ödeme tutarıyla check-out → **`409 ERR_ODEME_TUTARI` (`50042`)** + odanın hâlâ **`DOLU`** kalması ve yarım ödeme/log oluşmaması | 25 + 15 puan |
| **Tetikleyicilerin çalışması (3 zorunlu grup)** | (1) Çakışma engeli, (2) Check-in → **`DOLU`**, Check-out → **`TEMIZLIKTE`**, Temizlik → **`BOS`**, (3) `rezervasyon` ve `odeme` işlemlerinin **`islem_log`** ekranına JSON eski→yeni farkıyla düşmesi | 25 + 15 puan |
| **Stored Procedure & View çağrıları** | `sp_bos_odalar` (oda arama), `sp_konaklama_tutar` (hesap), `sp_aylik_rapor` (rapor), `v_bugun_giris_cikis` (bugün panosu), `v_oda_durum` (oda panosu) | 25 + 20 puan |
| **3 Rol & JWT Yetkilendirme** | `misafir01`, `resepsiyon1`, `yonetici` hesaplarıyla giriş ve rol bazlı ekranlar | 20 + 10 puan |
| **Postman / Swagger Testleri** | Swagger UI (`/swagger-ui.html`) ve Postman koleksiyonu (`pm.test` yeşil çıktıları) | 15 puan |
| **İndeks Performans Karşılaştırması + ER/3NF** | `docs/RAPOR.pdf` içinde Chen ER + EER, 3NF ve Q1–Q6 `EXPLAIN ANALYZE` (`rezervasyon` tarihleri, `oda_no`, `misafir.eposta`) | 30 + 25 + 15 puan |
| **Ek Puanlar (+10)** | (1) Rezervasyon onayında **Mailpit** (`http://localhost:8025`) Türkçe HTML e-posta, (2) **Recharts** aylık doluluk (`BarChart`) & gelir (`LineChart`) grafikleri | **+10 ek puan** |

---

## 2. Kayıt Öncesi Hazırlık (5 Dakika)

Kayda başlamadan önce temiz ve hatasız bir ortam kur:

1. **Veritabanını temiz sıfırla:**
   ```bash
   ./database/reset_db.sh otel_db
   ```
2. **4 servisi sırayla başlat:**
   - **Mailpit:** `mailpit` → `http://localhost:8025`
   - **Backend:**
     ```bash
     export DB_USERNAME=otel_app
     export DB_PASSWORD=otel_app123
     export JWT_SECRET=$(openssl rand -base64 32)
     cd backend && ./mvnw spring-boot:run
     ```
   - **Frontend:** `cd frontend && npm run dev` → `http://localhost:5173`
3. **Tarayıcıda 4 sekmeyi yan yana hazırla:**
   - Sekme 1: **Uygulama** (`http://localhost:5173`)
   - Sekme 2: **Mailpit** (`http://localhost:8025`)
   - Sekme 3: **Swagger UI** (`http://localhost:8080/swagger-ui.html`)
   - Sekme 4: **Rapor PDF** (`docs/RAPOR.pdf` açık olsun — ER diyagramı ve `EXPLAIN ANALYZE` tablosunu göstermek için)
   - *(Opsiyonel)* **Postman** penceresinde `docs/otel-api.postman_collection.json` içe aktarılmış olsun.
4. **Demo hesaplar (tüm şifreler `Sifre123!`):** `misafir01` · `resepsiyon1` · `yonetici`.

---

## 3. Dakika Dakika Video Akışı (Ne Göster + Ne Anlat)

### Bölüm 1 (0:00 – 0:45) · Giriş, Mimari ve Veritabanı Tasarımı
- **Ekranda Göster:** `docs/RAPOR.pdf` Sayfa 1–3 (Başlık, Chen ER ve EER diyagramları).
- **Ne Anlat:**
  - *"Merhaba, ben İlhan Sami Adaklı, ekip arkadaşım Yusuf Sercan İşçi ile Veritabanı Yönetim Sistemleri dersi için Otel Rezervasyon ve Konaklama Yönetim Sistemi geliştirdik."*
  - *"Sistemimiz MySQL 8.4 üzerinde 3NF'e uygun 13 tablo, 14 tetikleyici, 6 saklı yordam, 1 gece-bazlı fiyat fonksiyonu ve 4 görünümden oluşuyor. Backend tarafında Java 21 / Spring Boot 3.5 ve saf JDBC, frontend'de React + TypeScript + Tailwind + Recharts kullandık."*

### Bölüm 2 (0:45 – 2:30) · Misafir Akışı ve Çakışan Rezervasyon Trigger Engeli *(PDF Zorunlu #1)*
- **Ekranda Göster:** `http://localhost:5173/login` → `misafir01` / `Sifre123!` ile giriş.
  1. `/misafir/ara` ekranında gelecek bir tarih aralığı seç (ör. **bugünden +10 gün ila +13 gün**, örneğin `2027-03-10` → `2027-03-13`), oda tipi seç ve **Ara**'ya bas.
  2. Çıkan odalardan birini (ör. **Oda 305** veya listedeki ilk oda) seç, dinamik hesaplanan fiyatı göster ve **Rezervasyon Oluştur**'a bas → başarı bildirimi.
  3. `/misafir/rezervasyonlarim` ekranında yeni rezervasyonun **`BEKLEMEDE`** durumunda göründüğünü göster; `/misafir/gecmis` ekranına 5 saniye uğra (tamamlanmış konaklamalar).
  4. **Çakışma Testi (Çok Kritik!):**
     - Postman'da `B4 (Çakışma Demo)` isteğini (veya Swagger/UI üzerinden **aynı oda + çakışan tarihlerle** yeni rezervasyon isteğini) gönder.
     - Dönen **`409 Conflict` / `ERR_CAKISMA`** yanıtını ekranda net göster!
- **Ne Anlat:**
  - *"Boş oda araması doğrudan `sp_bos_odalar` saklı yordamını, fiyat hesabı ise `fn_oda_ucreti` fonksiyonunu çağırıyor. Fiyatlar sezonlara göre gece gece hesaplanır, tabloda tutar saklanmaz."*
  - *"Şimdi aynı odaya çakışan tarihlerde ikinci kez rezervasyon deniyoruz. Bu kontrol yalnızca Java'da değil, doğrudan veritabanında `trg_rezervasyon_bi` tetikleyicisi ve `sp_rezervasyon_kontrol` içindeki `FOR UPDATE` satır kilidiyle engelleniyor; MySQL `50001` fırlatıyor ve API bunu `409 ERR_CAKISMA` olarak dönüyor."*

### Bölüm 3 (2:30 – 4:15) · Resepsiyon: Onaylama + Mailpit *(Ek Puan #1)* + Check-in (`DOLU` Trigger)
- **Ekranda Göster:** Çıkış yap → `resepsiyon1` / `Sifre123!` ile giriş.
  1. `/resepsiyon/rezervasyonlar` ekranında az önce `misafir01`'in açtığı `BEKLEMEDE` rezervasyonu bul ve **Onayla** butonuna bas → durum **`ONAYLI`** olur.
  2. Hemen **Mailpit (`http://localhost:8025`)** sekmesine geç, gelen Türkçe HTML onay e-postasını aç ve içeriğini (rezervasyon no, oda, tarihler, tutar, giriş/çıkış saatleri) göster.
  3. `/resepsiyon/bugun` (`v_bugun_giris_cikis`) ekranına dön. Bugünkü bekleyen girişlerden birine **Check-in Yap**'a bas (`sp_checkin`).
  4. `/resepsiyon/odalar` (`v_oda_durum`) ekranına geç ve o odanın **`trg_konaklama_ai` tetikleyicisiyle otomatik `DOLU`** durumuna geçtiğini göster.
- **Ne Anlat:**
  - *"Rezervasyon onaylandığında `@TransactionalEventListener(AFTER_COMMIT)` ve `@Async` sayesinde yalnızca veritabanı commit edildikten sonra arka planda Mailpit üzerinden onay e-postası gönderilir; SMTP kapalı olsa bile onay işlemi geri alınmaz."*
  - *"Bugün panosu `v_bugun_giris_cikis` görünümünden gelir. Check-in yaptığımızda `sp_checkin` konaklama kaydını açar, `trg_konaklama_ai` tetikleyicisi ise odayı otomatik `DOLU` yapar."*

### Bölüm 4 (4:15 – 6:15) · Ek Hizmet + Başarısız Check-out `ROLLBACK` *(PDF Zorunlu #2)* + Doğru Check-out + Temizlik Trigger
- **Ekranda Göster:**
  1. `/resepsiyon/odalar` veya `/resepsiyon/bugun` ekranından aktif bir konaklamanın detayına (`/resepsiyon/konaklama/:id`) gir.
  2. **Ek Hizmet Ekle:** Örneğin 2 adet Kahvaltı veya 1 adet Spa ekle → `sp_konaklama_tutar` ile oda tutarı + ek hizmet + kalan borcun anında güncellendiğini göster.
  3. **Başarısız Check-out (`ROLLBACK` Demosu — En Kritik An!):**
     - Ödeme tutarı kutusuna kalan borçtan **bilerek eksik bir tutar** yaz (ör. `100` TL) ve **Check-out Yap**'a bas.
     - Ekranda **`409 ERR_ODEME_TUTARI`** hata kutusunu göster!
     - `/resepsiyon/odalar` sekmesine bak (veya sayfayı yenile): **odanın hâlâ `DOLU` kaldığını, konaklamanın kapanmadığını ve yarım ödeme yazılmadığını** göster.
  4. **Doğru Check-out:**
     - Şimdi **kalan borca tam eşit tutarı** gir, ödeme türünü (`KART`/`NAKIT`) seç ve **Check-out Yap**'a bas → işlem başarılı!
     - `/resepsiyon/odalar` ekranında o odanın `trg_konaklama_au` ile otomatik **`TEMIZLIKTE`** durumuna geçtiğini göster.
  5. **Temizlik Kaydı Trigger'ı:**
     - Aynı `TEMIZLIKTE` oda için kat görevlisi seçip **Temizlik Tamamlandı** kaydı ekle → `trg_temizlik_ai` ile odanın otomatik **`BOS`** durumuna döndüğünü göster.
- **Ne Anlat:**
  - *"Ek hizmet eklerken istemci fiyat göndermez; sunucu satış anındaki fiyatı `ek_hizmet`'ten kopyalar (3NF tarihsel fatura ilkesi)."*
  - *"`sp_checkout` tek bir `START TRANSACTION` bloğunda konaklamayı kapatır, odayı trigger ile `TEMIZLIKTE` yapar, ödemeyi ve logu yazar, sonra `sp_konaklama_tutar` ile toplamı kontrol eder. Tutar tutmadığı için `50042` fırlatıldı ve `EXIT HANDLER` tüm işlemi — oda durumu ve `islem_log` dahil — `ROLLBACK` ile geri aldı. Gördüğünüz gibi oda hâlâ `DOLU`."*
  - *"Tam tutarla check-out yapınca işlem `COMMIT` oldu, oda `TEMIZLIKTE` oldu; temizlik kaydı girince de `trg_temizlik_ai` odayı otomatik `BOS` yaptı."*

### Bölüm 5 (6:15 – 7:45) · Yönetici Paneli, `islem_log` *(PDF Zorunlu #3)* ve Recharts Grafikleri *(Ek Puan #2)*
- **Ekranda Göster:** Çıkış yap → `yonetici` / `Sifre123!` ile giriş.
  1. `/yonetici/raporlar`: Yıllık özet kartlarını, **Recharts Aylık Doluluk Oranı (`BarChart`)**, **Aylık Gelir (`LineChart`)** grafiklerini ve alttaki 12 satırlık tabloyu (`sp_aylik_rapor`) göster.
  2. `/yonetici/islem-loglari`: Az önce yaptığın rezervasyon ekleme, onaylama (`UPDATE`) ve ödeme (`INSERT`) kayıtlarının **`eskiDeger → yeniDeger` JSON farkı** ile otomatik loglandığını göster.
  3. 15–20 saniye hızlıca `/yonetici/sezon-fiyatlari`, `/yonetici/odalar` ve `/yonetici/personel` ekranlarını göstererek tüm CRUD ekranlarının çalıştığını belirt.
- **Ne Anlat:**
  - *"Rapor ekranı doğrudan `sp_aylik_rapor` saklı yordamından beslenir; ay sınırını aşan rezervasyonlar gün bazında doğru aylara bölünür ve Recharts ile görselleştirilir."*
  - *"Denetim logları ekranında gördüğünüz tüm kayıtlar uygulama kodundan değil, doğrudan `rezervasyon` ve `odeme` tablolarındaki 6 `AFTER INSERT/UPDATE/DELETE` tetikleyicisi tarafından `JSON_OBJECT` ile otomatik yazılır."*

### Bölüm 6 (7:45 – 8:45) · Swagger / Postman Testleri ve `EXPLAIN ANALYZE` Performans Kanıtı
- **Ekranda Göster:**
  1. **Swagger UI (`http://localhost:8080/swagger-ui.html`):** Uç noktaların listesini hızlıca kaydır (Auth, Misafir, Resepsiyon, Admin).
  2. **Postman:** `docs/otel-api.postman_collection.json` içindeki 4 klasörü (50 istek) ve bir isteğin altındaki yeşil **`Test Results (pm.test)`** sekmesini göster (ör. `A2 Login` veya `C9 ROLLBACK Demo`).
  3. **`docs/RAPOR.pdf` Sayfa 6 (İndeks Performans Tablosu):** Q1–Q6 `EXPLAIN ANALYZE` karşılaştırmasını göster (`idx_rez_oda_tarih` 3.6×, `uq_oda_oda_no` 253×, `uq_misafir_eposta` 664×, `Sort` eliminasyonu).
- **Ne Anlat:**
  - *"Tüm API uç noktaları Swagger UI ve 50 istekli Postman koleksiyonuyla test edilmiştir; ayrıca 62 otomatik JUnit/entegrasyon testi ve 15/15 SQL doğrulama kontrolü yeşil geçmektedir."*
  - *"Raporumuzda şartnamenin istediği rezervasyon tarihleri, `oda_no` ve `misafir.eposta` sütunları için gerçek `EXPLAIN ANALYZE` indeksli ve `IGNORE INDEX` karşılaştırmaları yer almaktadır. Dinlediğiniz için teşekkürler."*

---

## 4. Projede Kesin Hakim Olman Gereken 8 Konu (Hoca Sorarsa Net Cevaplar)

Video çekerken veya sözlü sunumda takılmamak için şu 8 noktayı kendi cümlelerinle bilmen yeterli (detaylı 15 soru-cevap `docs/OZET.md` sonunda hazır):

1. **3NF & `konaklama_hizmeti.birim_fiyat`:**
   - *"Tüm 13 tabloda tek sütunlu PK (`id`) var; kısmi ve geçişli bağımlılık yok. Rezervasyon tutarı türetilmiş olduğu için tabloda saklanmaz (`fn_oda_ucreti` hesaplar). `konaklama_hizmeti.birim_fiyat` ise katalog kopyası değil, satış anındaki tarihsel fatura fiyatıdır."*
2. **Yarı-Açık Tarih Aralığı ve Yarış Koşulu (Race Condition):**
   - *"Aralık `[giris, cikis)` yarı-açıktır (`yeni_giris < mevcut_cikis AND yeni_cikis > mevcut_giris`), yani 12'sinde çıkışla 12'sinde giriş çakışmaz. Eşzamanlı isteklerde `sp_rezervasyon_kontrol` önce `oda` satırını `FOR UPDATE` ile kilitler, ikinci istek bekler ve `FOR SHARE` ile çakışmayı görüp `50001` alır."*
3. **`sp_checkout` Atomik `ROLLBACK` ve `@Transactional(NOT_SUPPORTED)`:**
   - *"`sp_checkout` kendi `START TRANSACTION / COMMIT / ROLLBACK` bloğunu yönetir. Spring dışarıda transaction açarsa MySQL örtük commit yapar; bunu engellemek için `KonaklamaService.checkout` üzerinde `Propagation.NOT_SUPPORTED` kullandık. `islem_log` dahil tüm tablolar `InnoDB` olduğu için hatada hiçbir kalıntı kalmaz."*
4. **`fn_oda_ucreti` (Sezon + Temel Fiyat):**
   - *"`WITH RECURSIVE` ile her geceyi tek tek üretir, o geceye denk gelen `sezon_fiyati` varsa onu, yoksa `oda_tipi.temel_fiyat` değerini alır; iki sezona yayılan rezervasyonlar hatasız hesaplanır."*
5. **Neden Hibernate Yerine `@Repository` + `JdbcTemplate` / `SimpleJdbcCall`?**
   - *"İş kuralları ve oda durumu geçişleri MySQL trigger/SP katmanında olduğu için Hibernate önbelleğiyle bayat veri çelişkisini önledik; tüm SQL'ler `?` parametreli `PreparedStatement` olduğu için SQL Injection'a tamamen kapalı."*
6. **Stateless JWT & IDOR Koruması:**
   - *"Sunucuda session yok; her istekte `JwtAuthFilter` HS256 token'ı doğrular. İstemciden asla `misafirId` alınmaz, kimlik JWT'den gelir; başkasının rezervasyonuna erişim `403 ERR_YETKISIZ` döner. `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` ortam değişkenlerinden okunur."*
7. **Asenkron Mailpit (`AFTER_COMMIT` + `@Async`):**
   - *"Onay işlemi DB'de kesin commit olmadan mail gitmez (`AFTER_COMMIT`), HTTP yanıtını bekletmez (`@Async`), SMTP kapalı olsa bile `try/catch` ile izole edilir ve onay bozulmaz."*
8. **`EXPLAIN ANALYZE` İndeks Kazanımı:**
   - *"Bileşik `idx_rez_oda_tarih` ile `Table scan` (206 satır) yerine `Index range scan + ICP` (1 satır); `uq_oda_oda_no` ve `uq_misafir_eposta` ile `const` erişimi (1 satır); `idx_sezon_tip_tarih` ve `idx_log_zaman` ile ters tarama sayesinde `Sort` tamamen kalktı."*

---

## 5. Kayıt Sırasında Küçük İpuçları

- **Gizlilik:** Terminalde gerçek kişisel şifre veya gizli anahtar göstermemeye dikkat et (demo için `otel_app123` ve tek kullanımlık `openssl rand -base64 32` sorun değil).
- **Okunabilirlik:** Tarayıcı yakınlaştırmasını `%110` yaparsan tablolar, hata kutuları ve grafikler YouTube'da çok net okunur.
- **Kayıt Sonrası:** Videoyu YouTube'a yükleyip linkini verdiğinde `README.md` ve `docs/RAPOR.md`/`docs/RAPOR.pdf` içine ekleyip tek temiz commit ile GitHub'a pushlayabiliriz.
