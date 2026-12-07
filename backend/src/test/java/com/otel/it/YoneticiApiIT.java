package com.otel.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class YoneticiApiIT extends AbstractIT {

    private String login(String kullaniciAdi, String sifre) throws Exception {
        String body = """
                {
                  "kullaniciAdi": "%s",
                  "sifre": "%s"
                }
                """.formatted(kullaniciAdi, sifre);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
    }

    private String login(String kullaniciAdi) throws Exception {
        return login(kullaniciAdi, "Sifre123!");
    }

    @Test
    void misafirAndResepsiyonTokensGet403OnAllAdminEndpoints() throws Exception {
        String[] nonAdminTokens = {login("misafir01"), login("resepsiyon1")};

        for (String token : nonAdminTokens) {
            mockMvc.perform(get("/api/admin/oda-tipleri")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(get("/api/admin/odalar")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(patch("/api/admin/odalar/1/durum")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"durum": "BAKIMDA"}
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(get("/api/admin/sezon-fiyatlari")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(get("/api/admin/ek-hizmetler")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(get("/api/admin/personel")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(get("/api/admin/raporlar/aylik")
                            .header("Authorization", "Bearer " + token)
                            .param("yil", String.valueOf(LocalDate.now().getYear())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

            mockMvc.perform(get("/api/admin/islem-loglari")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));
        }
    }

    @Test
    void d1OdaTipiCrudAndInUseDeleteError() throws Exception {
        String token = login("yonetici");

        mockMvc.perform(get("/api/admin/oda-tipleri")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        MvcResult created = mockMvc.perform(post("/api/admin/oda-tipleri")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipAdi": "Kral Dairesi",
                                  "kapasite": 5,
                                  "aciklama": "Teraslı özel süit",
                                  "temelFiyat": 8500.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.tipAdi").value("Kral Dairesi"))
                .andExpect(jsonPath("$.kapasite").value(5))
                .andExpect(jsonPath("$.temelFiyat").value(8500.00))
                .andReturn();

        int id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asInt();

        // Duplicate tipAdi -> 409 ERR_TEKRAR_KAYIT
        mockMvc.perform(post("/api/admin/oda-tipleri")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipAdi": "Kral Dairesi",
                                  "kapasite": 4,
                                  "aciklama": null,
                                  "temelFiyat": 9000.00
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_TEKRAR_KAYIT"));

        mockMvc.perform(put("/api/admin/oda-tipleri/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipAdi": "Kral Dairesi Plus",
                                  "kapasite": 6,
                                  "aciklama": "Güncellenmiş açıklama",
                                  "temelFiyat": 9500.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipAdi").value("Kral Dairesi Plus"))
                .andExpect(jsonPath("$.kapasite").value(6))
                .andExpect(jsonPath("$.temelFiyat").value(9500.00));

        mockMvc.perform(delete("/api/admin/oda-tipleri/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Kullanılan oda tipi silinemez -> 409 ERR_KAYIT_KULLANIMDA
        mockMvc.perform(delete("/api/admin/oda-tipleri/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_KAYIT_KULLANIMDA"));
    }

    @Test
    void d2d3OdaCrudAndStatusTransitions() throws Exception {
        String token = login("yonetici");

        mockMvc.perform(get("/api/admin/odalar")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20));

        MvcResult created = mockMvc.perform(post("/api/admin/odalar")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaNo": "501",
                                  "kat": 5,
                                  "odaTipiId": 2
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.odaNo").value("501"))
                .andExpect(jsonPath("$.tipAdi").value("Deluxe"))
                .andExpect(jsonPath("$.durum").value("BOS"))
                .andReturn();

        int odaId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asInt();

        // D3: BOS -> BAKIMDA
        mockMvc.perform(patch("/api/admin/odalar/" + odaId + "/durum")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"durum": "BAKIMDA"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("BAKIMDA"));

        // D2: PUT durumu değiştirmemeli (hâlâ BAKIMDA kalmalı)
        mockMvc.perform(put("/api/admin/odalar/" + odaId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaNo": "502",
                                  "kat": 5,
                                  "odaTipiId": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.odaNo").value("502"))
                .andExpect(jsonPath("$.tipAdi").value("Suit"))
                .andExpect(jsonPath("$.durum").value("BAKIMDA"));

        // D3: BAKIMDA -> BOS
        mockMvc.perform(patch("/api/admin/odalar/" + odaId + "/durum")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"durum": "BOS"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("BOS"));

        // D3: BOS -> DOLU yasak -> 409 ERR_DURUM_GECISI
        mockMvc.perform(patch("/api/admin/odalar/" + odaId + "/durum")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"durum": "DOLU"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_DURUM_GECISI"));

        // D3: DOLU odaya BAKIMDA yasak -> 409 ERR_DURUM_GECISI
        Integer doluOdaId = jdbcTemplate.queryForObject(
                "SELECT id FROM oda WHERE durum = 'DOLU' LIMIT 1", Integer.class);
        mockMvc.perform(patch("/api/admin/odalar/" + doluOdaId + "/durum")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"durum": "BAKIMDA"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_DURUM_GECISI"));

        // Yeni odayı sil -> 204
        mockMvc.perform(delete("/api/admin/odalar/" + odaId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Kullanılan seed odası silinemez -> 409 ERR_KAYIT_KULLANIMDA
        mockMvc.perform(delete("/api/admin/odalar/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_KAYIT_KULLANIMDA"));
    }

    @Test
    void d4SezonFiyatiCrudAndOverlap50010() throws Exception {
        String token = login("yonetici");
        int currentYear = LocalDate.now().getYear();

        mockMvc.perform(get("/api/admin/sezon-fiyatlari")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(18))
                .andExpect(jsonPath("$[0].tipAdi").isNotEmpty());

        // Çakışan yaz sezonu -> 409 ERR_SEZON_CAKISMA (50010, trg_sezon_fiyati_bi)
        mockMvc.perform(post("/api/admin/sezon-fiyatlari")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaTipiId": 1,
                                  "sezonAdi": "Çakışan Yaz",
                                  "baslangicTarihi": "%d-07-01",
                                  "bitisTarihi": "%d-07-15",
                                  "gecelikFiyat": 2400.00
                                }
                                """.formatted(currentYear, currentYear)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_SEZON_CAKISMA"));

        // Çakışmayan yeni sezon -> 201
        MvcResult created = mockMvc.perform(post("/api/admin/sezon-fiyatlari")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaTipiId": 1,
                                  "sezonAdi": "Bahar 2031",
                                  "baslangicTarihi": "2031-04-01",
                                  "bitisTarihi": "2031-05-15",
                                  "gecelikFiyat": 1800.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipAdi").value("Standart"))
                .andExpect(jsonPath("$.sezonAdi").value("Bahar 2031"))
                .andExpect(jsonPath("$.gecelikFiyat").value(1800.00))
                .andReturn();

        int sezonId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asInt();

        // Güncelleme -> 200
        mockMvc.perform(put("/api/admin/sezon-fiyatlari/" + sezonId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaTipiId": 1,
                                  "sezonAdi": "Bahar 2031 Güncel",
                                  "baslangicTarihi": "2031-04-05",
                                  "bitisTarihi": "2031-05-10",
                                  "gecelikFiyat": 1950.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sezonAdi").value("Bahar 2031 Güncel"))
                .andExpect(jsonPath("$.gecelikFiyat").value(1950.00));

        // Güncellemede çakışma -> 409 ERR_SEZON_CAKISMA (50010, trg_sezon_fiyati_bu)
        mockMvc.perform(put("/api/admin/sezon-fiyatlari/" + sezonId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaTipiId": 1,
                                  "sezonAdi": "Çakışan Güncelleme",
                                  "baslangicTarihi": "%d-08-01",
                                  "bitisTarihi": "%d-08-10",
                                  "gecelikFiyat": 2600.00
                                }
                                """.formatted(currentYear, currentYear)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_SEZON_CAKISMA"));

        mockMvc.perform(delete("/api/admin/sezon-fiyatlari/" + sezonId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void d5EkHizmetCrudAndInUseDeleteError() throws Exception {
        String token = login("yonetici");

        mockMvc.perform(get("/api/admin/ek-hizmetler")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));

        MvcResult created = mockMvc.perform(post("/api/admin/ek-hizmetler")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hizmetAdi": "Havalimanı Transfer",
                                  "birimFiyat": 1200.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hizmetAdi").value("Havalimanı Transfer"))
                .andExpect(jsonPath("$.birimFiyat").value(1200.00))
                .andReturn();

        int id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asInt();

        mockMvc.perform(put("/api/admin/ek-hizmetler/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hizmetAdi": "VIP Transfer",
                                  "birimFiyat": 1500.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hizmetAdi").value("VIP Transfer"))
                .andExpect(jsonPath("$.birimFiyat").value(1500.00));

        mockMvc.perform(delete("/api/admin/ek-hizmetler/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Kullanılan ek hizmet silinemez -> 409 ERR_KAYIT_KULLANIMDA
        mockMvc.perform(delete("/api/admin/ek-hizmetler/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_KAYIT_KULLANIMDA"));
    }

    @Test
    void d6PersonelCrudWithAccountAndRollbackRules() throws Exception {
        String token = login("yonetici");

        mockMvc.perform(get("/api/admin/personel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));

        // KAT_GOREVLISI için hesap verilirse -> 400 ERR_DOGRULAMA
        mockMvc.perform(post("/api/admin/personel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ad": "Hasan",
                                  "soyad": "Yılmaz",
                                  "gorev": "KAT_GOREVLISI",
                                  "iseGirisTarihi": "2026-01-10",
                                  "hesap": {
                                    "kullaniciAdi": "kat_hesap",
                                    "sifre": "Sifre123!",
                                    "rol": "RESEPSIYON"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_DOGRULAMA"))
                .andExpect(jsonPath("$.alanHatalari[0].alan").value("hesap"));

        // Tekrarlanan kullanıcı adı -> 409 ERR_TEKRAR_KAYIT + personel INSERT geri alınır
        Integer countBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM personel", Integer.class);
        mockMvc.perform(post("/api/admin/personel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ad": "Deneme",
                                  "soyad": "Rollback",
                                  "gorev": "RESEPSIYON",
                                  "iseGirisTarihi": "2026-01-10",
                                  "hesap": {
                                    "kullaniciAdi": "resepsiyon1",
                                    "sifre": "Sifre123!",
                                    "rol": "RESEPSIYON"
                                  }
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_TEKRAR_KAYIT"));
        Integer countAfterDup = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM personel", Integer.class);
        assertThat(countAfterDup).isEqualTo(countBefore);

        // Personel + hesap oluşturma -> 201 ve yeni hesapla giriş yapılabilir
        MvcResult created = mockMvc.perform(post("/api/admin/personel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ad": "Selim",
                                  "soyad": "Kara",
                                  "gorev": "RESEPSIYON",
                                  "iseGirisTarihi": "2026-03-01",
                                  "hesap": {
                                    "kullaniciAdi": "Resepsiyon.Yeni",
                                    "sifre": "Sifre123!",
                                    "rol": "RESEPSIYON"
                                  }
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ad").value("Selim"))
                .andExpect(jsonPath("$.kullaniciAdi").value("resepsiyon.yeni"))
                .andReturn();

        int personelId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asInt();
        assertThat(login("resepsiyon.yeni", "Sifre123!")).isNotBlank();

        // PUT hesap alanını yok sayar, ad/soyad güncellenir
        mockMvc.perform(put("/api/admin/personel/" + personelId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ad": "Selim Can",
                                  "soyad": "Kara",
                                  "gorev": "RESEPSIYON",
                                  "iseGirisTarihi": "2026-03-01",
                                  "hesap": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ad").value("Selim Can"))
                .andExpect(jsonPath("$.kullaniciAdi").value("resepsiyon.yeni"));

        // Silme: önce kullanici sonra personel -> 204
        mockMvc.perform(delete("/api/admin/personel/" + personelId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Referanslı personel (id=1 Ayşe Demir) silinemez -> 409 ve kullanici hesabı geri alınır
        mockMvc.perform(delete("/api/admin/personel/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_KAYIT_KULLANIMDA"));
        Integer resepsiyon1Exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM kullanici WHERE kullanici_adi = 'resepsiyon1'", Integer.class);
        assertThat(resepsiyon1Exists).isEqualTo(1);
    }

    @Test
    void d7AylikRaporReturns12MonthsAndValidatesYear() throws Exception {
        String token = login("yonetici");
        int currentYear = LocalDate.now().getYear();

        MvcResult res = mockMvc.perform(get("/api/admin/raporlar/aylik")
                        .header("Authorization", "Bearer " + token)
                        .param("yil", String.valueOf(currentYear)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].ay").value(1))
                .andExpect(jsonPath("$[11].ay").value(12))
                .andReturn();

        JsonNode arr = objectMapper.readTree(res.getResponse().getContentAsString());
        int activeMonths = 0;
        for (JsonNode item : arr) {
            BigDecimal oran = item.get("dolulukOrani").decimalValue();
            assertThat(oran).isBetween(BigDecimal.ZERO, new BigDecimal("100.00"));
            if (item.get("doluGece").asInt() > 0 && item.get("gelir").decimalValue().compareTo(BigDecimal.ZERO) > 0) {
                activeMonths++;
            }
        }
        assertThat(activeMonths).isGreaterThanOrEqualTo(4);

        // Geçersiz yıl -> 400 ERR_GECERSIZ_YIL (50007)
        mockMvc.perform(get("/api/admin/raporlar/aylik")
                        .header("Authorization", "Bearer " + token)
                        .param("yil", "1999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_GECERSIZ_YIL"));
    }

    @Test
    void d8IslemLoglariReturnsJsonObjectsAndValidatesQueryParams() throws Exception {
        String yoneticiToken = login("yonetici");
        String misafirToken = login("misafir01");

        // En az bir rezervasyon log kaydı oluştuğunu garanti et (ileri tarihli oluştur + iptal et)
        LocalDate giris = LocalDate.now().plusDays(120);
        MvcResult rezRes = mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafirToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaId": 14,
                                  "girisTarihi": "%s",
                                  "cikisTarihi": "%s",
                                  "kisiSayisi": 1
                                }
                                """.formatted(giris, giris.plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn();
        int rezId = objectMapper.readTree(rezRes.getResponse().getContentAsString()).get("id").asInt();

        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isOk());

        MvcResult logRes = mockMvc.perform(get("/api/admin/islem-loglari")
                        .header("Authorization", "Bearer " + yoneticiToken)
                        .param("tablo", "rezervasyon")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tabloAdi").value("rezervasyon"))
                .andExpect(jsonPath("$[0].islem").value("UPDATE"))
                .andExpect(jsonPath("$[0].kayitId").value(rezId))
                .andReturn();

        JsonNode logs = objectMapper.readTree(logRes.getResponse().getContentAsString());
        assertThat(logs.size()).isLessThanOrEqualTo(10);
        // eskiDeger ve yeniDeger string değil, JSON nesnesi olmalı (SKILLS §2.4)
        assertThat(logs.get(0).get("eskiDeger").isObject()).isTrue();
        assertThat(logs.get(0).get("yeniDeger").isObject()).isTrue();
        assertThat(logs.get(0).get("yeniDeger").get("durum").asText()).isEqualTo("IPTAL");

        // Geçersiz tablo veya limit -> 400 ERR_DOGRULAMA
        mockMvc.perform(get("/api/admin/islem-loglari")
                        .header("Authorization", "Bearer " + yoneticiToken)
                        .param("tablo", "gecersiz_tablo")
                        .param("limit", "501"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_DOGRULAMA"));
    }
}
