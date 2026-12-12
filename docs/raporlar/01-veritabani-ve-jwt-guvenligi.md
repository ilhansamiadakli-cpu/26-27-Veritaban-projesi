# Veritabanı ve JWT Güvenliği İyileştirme Raporu

## 1. Genel Bilgiler

| Bilgi | Açıklama |
| --- | --- |
| Proje | Otel Rezervasyon ve Konaklama Yönetim Sistemi |
| Çalışma tarihi | 10.12.2026 |
| Geliştiren | Yusuf Sercan İşçi, İlhan Sami Adaklı |
| Çalışma alanı | Veritabanı ve uygulama güvenliği |
| Branch | fix/database-and-security |
| Durum | Temel iyileştirmeler tamamlandı, ek testler devam ediyor |

## 2. Çalışmanın Amacı

Bu çalışma, uygulamanın veritabanı bağlantı güvenliğini
iyileştirmek, hassas bilgilerin kaynak kod içerisinde
saklanmasını önlemek ve kimlik doğrulama mekanizmasının
güvenliğini artırmak amacıyla gerçekleştirilmiştir.

## 3. Tespit Edilen Güvenlik Sorunları

### 3.1. Kaynak Kod İçerisinde Hassas Bilgiler

Backend yapılandırma dosyasında veritabanı kullanıcı adı
ve parolasının doğrudan tanımlandığı tespit edilmiştir.

Bu durum, kaynak koda erişebilen kişilerin veritabanı
bağlantı bilgilerini öğrenmesine neden olabilir.

İlgili güvenlik kavramı: Hardcoded Credentials (CWE-798).

### 3.2. Varsayılan JWT Anahtarı

JWT imzalama anahtarının ortam değişkeni bulunmadığında
kaynak kodda tanımlanan varsayılan değeri kullandığı
tespit edilmiştir.

İmzalama anahtarının bilinmesi, kullanılan doğrulama
mekanizmasına bağlı olarak sahte oturum belirteçlerinin
oluşturulmasına neden olabilir.

### 3.3. MySQL Saat Dilimi Uyumsuzluğu

Uygulamanın Windows ortamında çalıştırılması sırasında
MySQL sunucusunun saat dilimi bilgisinin JDBC sürücüsü
tarafından tanınmadığı tespit edilmiştir.

Bu nedenle backend başlatılırken bağlantı ve Hibernate
yapılandırma hataları oluşmuştur.

## 4. Gerçekleştirilen İyileştirmeler

### 4.1. Ortam Değişkenlerinin Kullanılması

Veritabanı bağlantı bilgileri kaynak koddan ayrılarak
ortam değişkenlerine taşınmıştır.

Güncellenen yapılandırma:

​```yaml
username: ${DB_USERNAME}
password: ${DB_PASSWORD}
​```

Bu sayede gerçek bağlantı bilgilerinin GitHub deposunda
tutulması yerine çalışma ortamından alınması sağlanmıştır.

### 4.2. Veritabanı Parolasının Yenilenmesi

Uygulamanın MySQL bağlantısı için kullandığı otel_app
hesabının parolası yenilenmiştir.

Parola üretiminde MySQL'in rastgele parola oluşturma
özelliği kullanılmıştır.

​```sql
ALTER USER 'otel_app'@'localhost'
IDENTIFIED BY RANDOM PASSWORD;
​```

MySQL root hesabının parolası değiştirilmemiştir.

Gerçek parola güvenlik nedeniyle bu raporda
paylaşılmamaktadır.

### 4.3. Veritabanı Kullanıcı Yetkileri

Backend uygulamasının doğrudan root hesabıyla çalışması
yerine ayrı bir uygulama hesabı kullanılmıştır.

Uygulama hesabına otel_db veritabanı kapsamında aşağıdaki
yetkiler verilmiştir:

- SELECT
- INSERT
- UPDATE
- DELETE
- EXECUTE

Bu yaklaşım, En Az Ayrıcalık (Least Privilege) ilkesine
yönelik bir adımdır.

Ancak tablo bazlı yetkilerin ve denetim kayıtlarına
doğrudan erişimin ayrıca incelenmesi gerekmektedir.

### 4.4. JWT Anahtarının Güvenli Yönetimi

Kaynak kodda bulunan varsayılan JWT anahtarı kaldırılmış
ve ortam değişkeni kullanımı zorunlu hale getirilmiştir.

​```yaml
app:
  jwt:
    secret: ${JWT_SECRET}
    expiration-minutes: 480
​```

Yeni anahtar kaynak koddan bağımsız olarak çalışma
ortamında tanımlanmıştır.

Anahtar değişikliğinden sonra eski JWT ile yapılan
isteklerin reddedildiği ve yeniden giriş yapılarak
sistemin kullanılabildiği doğrulanmıştır.

### 4.5. MySQL Saat Dilimi Düzenlemesi

JDBC bağlantısındaki saat dilimi parametresi
aşağıdaki şekilde değiştirilmiştir.

Önceki değer:

​```
connectionTimeZone=SERVER
​```

Yeni değer:

​```
connectionTimeZone=Europe/Istanbul
​```

Bu düzenleme sonucunda yerel Windows ortamındaki
bağlantı problemi giderilmiştir.

## 5. Değiştirilen Kaynak Dosyası

​```
backend/src/main/resources/application.yml
​```

## 6. Test ve Doğrulama

| Test | Sonuç |
| --- | --- |
| MySQL bağlantısı | Başarılı |
| Backend başlatma | Başarılı |
| Frontend erişimi | Başarılı |
| Actuator sağlık kontrolü | UP |
| Yeni veritabanı parolasıyla bağlantı | Başarılı |
| Ortam değişkenleriyle çalışma | Başarılı |
| Eski JWT belirtecinin reddedilmesi | Başarılı |
| Yeni JWT ile oturum açılması | Başarılı |
| Yönetici paneline erişim | Başarılı |
| Mevcut denetim kayıtlarının görüntülenmesi | Başarılı |

Testler yerel geliştirme ortamında manuel olarak
gerçekleştirilmiştir.

## 7. Güvenlik Kazanımları

- Hassas yapılandırma bilgilerinin kaynak koddan ayrılması.
- Varsayılan JWT anahtarının kaldırılması.
- Yerel uygulama hesabının parolasının yenilenmesi.
- Veritabanı erişiminde ayrı uygulama hesabı kullanılması.
- Yerel geliştirme ortamındaki bağlantı uyumsuzluğunun
  giderilmesi.

## 8. Kalan Güvenlik Çalışmaları

- [ ] Veritabanı yetkilerinin tablo bazında incelenmesi.
- [ ] Audit Log kayıtlarının değiştirilmeye karşı korunması.
- [ ] JWT kimlik doğrulama ve yetkilendirme testleri.
- [ ] Frontend bağımlılıklarının güvenlik analizi.
- [ ] JDBC bağlantısının üretim ortamı güvenlik ayarlarının incelenmesi.
- [ ] Kurulum dokümantasyonunun güncellenmesi.

## 9. Önemli Güvenlik Notları

Kaynak koddan kaldırılan eski parola ve JWT anahtarı
Git geçmişinde bulunmaya devam edebilir.

Bu değerler tekrar kullanılmamalıdır.

Gerçek parolalar, JWT anahtarları ve yerel veritabanı
yedekleri GitHub deposuna yüklenmemelidir.

Gerçekleştirilen çalışmalar, uygulamanın tamamen güvenli
olduğunu veya üretim ortamına hazır olduğunu göstermez.

## 10. Sonuç

Veritabanı bağlantı yapılandırması ve JWT anahtar
yönetimi üzerinde temel güvenlik iyileştirmeleri
gerçekleştirilmiştir.

Değişikliklerden sonra uygulamanın yerel ortamda
çalışmaya devam ettiği doğrulanmıştır.

İleri güvenlik testleri ve Audit Log entegrasyonu,
geliştirme sürecinin sonraki aşamalarında ele alınacaktır.
