package com.otel.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ResepsiyonApiIT extends AbstractIT {

    private String login(String kullaniciAdi) throws Exception {
        String body = """
                {
                  "kullaniciAdi": "%s",
                  "sifre": "Sifre123!"
                }
                """.formatted(kullaniciAdi);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
    }

    @Test
    @Order(1)
    void c1c10c12c13ReadViewsAndLookupEndpointsReturnSeedData() throws Exception {
        String resepsiyonToken = login("resepsiyon1");
        String yoneticiToken = login("yonetici");

        // C1: v_bugun_giris_cikis -> 4 GIRIS + 4 CIKIS
        MvcResult bugunRes = mockMvc.perform(get("/api/resepsiyon/bugun")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andReturn();

        JsonNode bugunArr = objectMapper.readTree(bugunRes.getResponse().getContentAsString());
        int girisCount = 0;
        int cikisCount = 0;
        for (JsonNode item : bugunArr) {
            String hareket = item.get("hareket").asText();
            if ("GIRIS".equals(hareket)) {
                girisCount++;
            } else if ("CIKIS".equals(hareket)) {
                cikisCount++;
            }
        }
        assertThat(girisCount).isEqualTo(4);
        assertThat(cikisCount).isEqualTo(4);

        // C10: v_oda_durum -> 20 oda, odaNo ASC
        MvcResult durumRes = mockMvc.perform(get("/api/odalar/durum")
                        .header("Authorization", "Bearer " + yoneticiToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].odaNo").value("101"))
                .andExpect(jsonPath("$[19].odaNo").value("405"))
                .andReturn();

        JsonNode durumArr = objectMapper.readTree(durumRes.getResponse().getContentAsString());
        int doluCount = 0;
        for (JsonNode oda : durumArr) {
            if ("DOLU".equals(oda.get("durum").asText())) {
                doluCount++;
                assertThat(oda.get("aktifKonaklamaId").isNull()).isFalse();
                assertThat(oda.get("aktifMisafir").asText()).isNotBlank();
            }
        }
        assertThat(doluCount).isEqualTo(10);

        // C12: personel lookup (tümü ve KAT_GOREVLISI filtresi)
        mockMvc.perform(get("/api/personel")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));

        mockMvc.perform(get("/api/personel")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .param("gorev", "KAT_GOREVLISI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].gorev").value("KAT_GOREVLISI"))
                .andExpect(jsonPath("$[0].kullaniciAdi").isEmpty());

        // C13: ek hizmetler listesi
        mockMvc.perform(get("/api/ek-hizmetler")
                        .header("Authorization", "Bearer " + yoneticiToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].hizmetAdi").value("Kahvaltı"))
                .andExpect(jsonPath("$[0].birimFiyat").value(350.00));
    }

    @Test
    @Order(2)
    void misafirTokenGets403OnReceptionEndpointsAndOtherGuestReservation() throws Exception {
        String misafirToken = login("misafir01");

        mockMvc.perform(get("/api/resepsiyon/bugun")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(get("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(put("/api/rezervasyonlar/1/onayla")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(post("/api/konaklamalar/checkin")
                        .header("Authorization", "Bearer " + misafirToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rezervasyonId": 1}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(get("/api/konaklamalar/1/hizmetler")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(post("/api/konaklamalar/1/hizmetler")
                        .header("Authorization", "Bearer " + misafirToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ekHizmetId": 1, "adet": 1}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(get("/api/konaklamalar/1/hesap")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(post("/api/konaklamalar/1/checkout")
                        .header("Authorization", "Bearer " + misafirToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tutar": 100.00, "odemeTuru": "NAKIT"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(get("/api/odalar/durum")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(post("/api/temizlik")
                        .header("Authorization", "Bearer " + misafirToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"odaId": 19, "personelId": 3, "durum": "TAMAMLANDI"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(get("/api/personel")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        mockMvc.perform(get("/api/ek-hizmetler")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        // C3: kendi rezervasyonu -> 200, başkasının rezervasyonu -> 403
        Integer ownRezId = jdbcTemplate.queryForObject(
                "SELECT id FROM rezervasyon WHERE misafir_id = 1 LIMIT 1", Integer.class);
        Integer otherRezId = jdbcTemplate.queryForObject(
                "SELECT id FROM rezervasyon WHERE misafir_id <> 1 LIMIT 1", Integer.class);

        mockMvc.perform(get("/api/rezervasyonlar/" + ownRezId)
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownRezId))
                .andExpect(jsonPath("$.misafirId").value(1));

        mockMvc.perform(get("/api/rezervasyonlar/" + otherRezId)
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));
    }

    @Test
    @Order(3)
    void c2c3c4FilterApproveAndFutureCheckinDateError() throws Exception {
        String resepsiyonToken = login("resepsiyon1");

        // C2: BEKLEMEDE filtresi
        MvcResult pendingRes = mockMvc.perform(get("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .param("durum", "BEKLEMEDE"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode pendingArr = objectMapper.readTree(pendingRes.getResponse().getContentAsString());
        assertThat(pendingArr.size()).isGreaterThan(0);
        for (JsonNode item : pendingArr) {
            assertThat(item.get("durum").asText()).isEqualTo("BEKLEMEDE");
        }

        // C2: tarih filtresi (bugün aktif olanlar)
        LocalDate today = LocalDate.now();
        MvcResult dateRes = mockMvc.perform(get("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .param("tarih", today.toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dateArr = objectMapper.readTree(dateRes.getResponse().getContentAsString());
        assertThat(dateArr.size()).isGreaterThan(0);
        for (JsonNode item : dateArr) {
            LocalDate giris = LocalDate.parse(item.get("girisTarihi").asText());
            LocalDate cikis = LocalDate.parse(item.get("cikisTarihi").asText());
            assertThat(giris).isBeforeOrEqualTo(today);
            assertThat(cikis).isAfter(today);
        }

        // Gelecek tarihli BEKLEMEDE bir rezervasyonu bul (oda 19/20, giris > bugün)
        Integer futurePendingRezId = jdbcTemplate.queryForObject(
                "SELECT id FROM rezervasyon WHERE durum = 'BEKLEMEDE' AND giris_tarihi > CURDATE() ORDER BY id LIMIT 1",
                Integer.class);

        // C3: resepsiyon tekil rezervasyonu okuyabilir
        mockMvc.perform(get("/api/rezervasyonlar/" + futurePendingRezId)
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(futurePendingRezId))
                .andExpect(jsonPath("$.durum").value("BEKLEMEDE"));

        // C4: BEKLEMEDE -> ONAYLI
        mockMvc.perform(put("/api/rezervasyonlar/" + futurePendingRezId + "/onayla")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(futurePendingRezId))
                .andExpect(jsonPath("$.durum").value("ONAYLI"));

        // C4: zaten ONAYLI olanı tekrar onaylama -> 409 ERR_DURUM_GECISI
        mockMvc.perform(put("/api/rezervasyonlar/" + futurePendingRezId + "/onayla")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_DURUM_GECISI"));

        // C5: gelecek tarihli ONAYLI rezervasyona check-in -> 409 ERR_CHECKIN_TARIHI (50032)
        mockMvc.perform(post("/api/konaklamalar/checkin")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rezervasyonId": %d}
                                """.formatted(futurePendingRezId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_CHECKIN_TARIHI"));
    }

    @Test
    @Order(4)
    void endToEndCheckinServiceRollbackCheckoutAndCleaningFlowOnRoom101() throws Exception {
        String resepsiyonToken = login("resepsiyon1");

        Integer rezId101 = jdbcTemplate.queryForObject(
                "SELECT rezervasyon_id FROM v_bugun_giris_cikis WHERE hareket = 'GIRIS' AND oda_no = '101'",
                Integer.class);
        Integer odaId101 = jdbcTemplate.queryForObject(
                "SELECT id FROM oda WHERE oda_no = '101'", Integer.class);

        // 1) C5: Check-in (sp_checkin) -> 201 Created, oda 101 DOLU
        MvcResult checkinRes = mockMvc.perform(post("/api/konaklamalar/checkin")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rezervasyonId": %d}
                                """.formatted(rezId101)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.konaklamaId").isNumber())
                .andExpect(jsonPath("$.rezervasyonId").value(rezId101))
                .andExpect(jsonPath("$.odaNo").value("101"))
                .andReturn();

        int konaklamaId = objectMapper.readTree(checkinRes.getResponse().getContentAsString())
                .get("konaklamaId")
                .asInt();

        String oda101DurumAfterCheckin = jdbcTemplate.queryForObject(
                "SELECT durum FROM oda WHERE id = ?", String.class, odaId101);
        assertThat(oda101DurumAfterCheckin).isEqualTo("DOLU");

        // 2) C5: Aynı rezervasyona ikinci check-in -> 409 ERR_ZATEN_CHECKIN (50033)
        mockMvc.perform(post("/api/konaklamalar/checkin")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rezervasyonId": %d}
                                """.formatted(rezId101)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_ZATEN_CHECKIN"));

        // 3) C8: Başlangıç hesabı (hizmet = 0, odenen = 0)
        MvcResult hesapBeforeRes = mockMvc.perform(get("/api/konaklamalar/" + konaklamaId + "/hesap")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.konaklamaId").value(konaklamaId))
                .andExpect(jsonPath("$.hizmetTutari").value(0.00))
                .andExpect(jsonPath("$.odenen").value(0.00))
                .andReturn();
        BigDecimal odaTutari = objectMapper.readTree(hesapBeforeRes.getResponse().getContentAsString())
                .get("odaTutari")
                .decimalValue();

        // 4) C7: Ek hizmet ekle (Kahvaltı 350.00 x 2 = 700.00)
        mockMvc.perform(post("/api/konaklamalar/" + konaklamaId + "/hizmetler")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ekHizmetId": 1, "adet": 2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.konaklamaId").value(konaklamaId))
                .andExpect(jsonPath("$.ekHizmetId").value(1))
                .andExpect(jsonPath("$.hizmetAdi").value("Kahvaltı"))
                .andExpect(jsonPath("$.adet").value(2))
                .andExpect(jsonPath("$.birimFiyat").value(350.00))
                .andExpect(jsonPath("$.tutar").value(700.00));

        // C6: Hizmet listesinde görünür
        mockMvc.perform(get("/api/konaklamalar/" + konaklamaId + "/hizmetler")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].hizmetAdi").value("Kahvaltı"))
                .andExpect(jsonPath("$[0].tutar").value(700.00));

        // 5) C8: Güncellenmiş hesap (toplam = odaTutari + 700.00)
        BigDecimal expectedTotal = odaTutari.add(new BigDecimal("700.00"));
        MvcResult hesapAfterService = mockMvc.perform(get("/api/konaklamalar/" + konaklamaId + "/hesap")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hizmetTutari").value(700.00))
                .andExpect(jsonPath("$.odenen").value(0.00))
                .andReturn();
        BigDecimal kalan = objectMapper.readTree(hesapAfterService.getResponse().getContentAsString())
                .get("kalan")
                .decimalValue();
        assertThat(kalan).isEqualByComparingTo(expectedTotal);

        // 6) C9: Eksik ödeme ile check-out -> 409 ERR_ODEME_TUTARI (50042) + ATOMİK ROLLBACK kanıtı
        Integer logCountBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM islem_log", Integer.class);

        mockMvc.perform(post("/api/konaklamalar/" + konaklamaId + "/checkout")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tutar": 100.00, "odemeTuru": "NAKIT"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_ODEME_TUTARI"));

        // ROLLBACK sonrası DB'de hiçbir şey değişmemiş olmalı
        Integer logCountAfterRollback = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM islem_log", Integer.class);
        Integer odemeCountAfterRollback = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM odeme WHERE konaklama_id = ?", Integer.class, konaklamaId);
        Object cikisZamaniAfterRollback = jdbcTemplate.queryForObject(
                "SELECT cikis_zamani FROM konaklama WHERE id = ?", Object.class, konaklamaId);
        String odaDurumAfterRollback = jdbcTemplate.queryForObject(
                "SELECT durum FROM oda WHERE id = ?", String.class, odaId101);
        String rezDurumAfterRollback = jdbcTemplate.queryForObject(
                "SELECT durum FROM rezervasyon WHERE id = ?", String.class, rezId101);

        assertThat(logCountAfterRollback).isEqualTo(logCountBefore);
        assertThat(odemeCountAfterRollback).isZero();
        assertThat(cikisZamaniAfterRollback).isNull();
        assertThat(odaDurumAfterRollback).isEqualTo("DOLU");
        assertThat(rezDurumAfterRollback).isEqualTo("ONAYLI");

        mockMvc.perform(get("/api/konaklamalar/" + konaklamaId + "/hesap")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.odenen").value(0.00));

        // 7) C9: Tam ödeme ile check-out -> 200 OK, oda TEMIZLIKTE, rezervasyon TAMAMLANDI
        mockMvc.perform(post("/api/konaklamalar/" + konaklamaId + "/checkout")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tutar": %s, "odemeTuru": "KART"}
                                """.formatted(kalan.toPlainString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.konaklamaId").value(konaklamaId))
                .andExpect(jsonPath("$.odemeId").isNumber())
                .andExpect(jsonPath("$.odemeTuru").value("KART"))
                .andExpect(jsonPath("$.odaDurumu").value("TEMIZLIKTE"));

        String rezDurumAfterCheckout = jdbcTemplate.queryForObject(
                "SELECT durum FROM rezervasyon WHERE id = ?", String.class, rezId101);
        Integer logCountAfterCheckout = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM islem_log", Integer.class);
        assertThat(rezDurumAfterCheckout).isEqualTo("TAMAMLANDI");
        assertThat(logCountAfterCheckout).isEqualTo(logCountBefore + 2);

        // 8) C9: İkinci check-out denemesi -> 409 ERR_ZATEN_CHECKOUT (50041)
        mockMvc.perform(post("/api/konaklamalar/" + konaklamaId + "/checkout")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tutar": %s, "odemeTuru": "KART"}
                                """.formatted(kalan.toPlainString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_ZATEN_CHECKOUT"));

        // 9) C11: Kat görevlisi olmayan personelle temizlik kaydı -> 400 ERR_DOGRULAMA
        mockMvc.perform(post("/api/temizlik")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"odaId": %d, "personelId": 1, "durum": "TAMAMLANDI"}
                                """.formatted(odaId101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_DOGRULAMA"))
                .andExpect(jsonPath("$.alanHatalari[0].alan").value("personelId"));

        // 10) C11: Kat görevlisi (id=3) ile temizlik -> 201 Created, trg_temizlik_ai ile oda BOS
        mockMvc.perform(post("/api/temizlik")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"odaId": %d, "personelId": 3, "durum": "TAMAMLANDI"}
                                """.formatted(odaId101)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.odaId").value(odaId101))
                .andExpect(jsonPath("$.odaDurum").value("BOS"));

        String oda101DurumFinal = jdbcTemplate.queryForObject(
                "SELECT durum FROM oda WHERE id = ?", String.class, odaId101);
        assertThat(oda101DurumFinal).isEqualTo("BOS");
    }

    @Test
    @Order(5)
    void closedStayRejectsNewExtraServiceWith50020() throws Exception {
        String resepsiyonToken = login("resepsiyon1");

        Integer konaklamaId105 = jdbcTemplate.queryForObject(
                "SELECT konaklama_id FROM v_bugun_giris_cikis WHERE hareket = 'CIKIS' AND oda_no = '105'",
                Integer.class);

        MvcResult hesapRes = mockMvc.perform(get("/api/konaklamalar/" + konaklamaId105 + "/hesap")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andReturn();
        BigDecimal kalan = objectMapper.readTree(hesapRes.getResponse().getContentAsString())
                .get("kalan")
                .decimalValue();

        mockMvc.perform(post("/api/konaklamalar/" + konaklamaId105 + "/checkout")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tutar": %s, "odemeTuru": "NAKIT"}
                                """.formatted(kalan.toPlainString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.odaDurumu").value("TEMIZLIKTE"));

        // C7: Kapanmış konaklamaya hizmet ekleme -> 409 ERR_KONAKLAMA_KAPALI (50020)
        mockMvc.perform(post("/api/konaklamalar/" + konaklamaId105 + "/hizmetler")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ekHizmetId": 1, "adet": 1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_KONAKLAMA_KAPALI"));
    }
}
