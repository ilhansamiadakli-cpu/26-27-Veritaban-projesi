package com.otel.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class MisafirApiIT extends AbstractIT {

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
    void b1OdaTipleriListsAllTypesAndRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/oda-tipleri"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.kod").value("ERR_KIMLIK"));

        String misafirToken = login("misafir01");
        mockMvc.perform(get("/api/oda-tipleri")
                        .header("Authorization", "Bearer " + misafirToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].tipAdi").value("Standart"))
                .andExpect(jsonPath("$[0].kapasite").value(2))
                .andExpect(jsonPath("$[0].temelFiyat").value(1500.00))
                .andExpect(jsonPath("$[1].tipAdi").value("Deluxe"))
                .andExpect(jsonPath("$[2].tipAdi").value("Suit"));

        String resepsiyonToken = login("resepsiyon1");
        mockMvc.perform(get("/api/oda-tipleri")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void b2MusaitOdalarMatchesSpAndValidatesDates() throws Exception {
        String token = login("misafir01");
        LocalDate giris = LocalDate.now().plusDays(70);
        LocalDate cikis = giris.plusDays(3);

        List<Integer> expectedOdaIds = jdbcTemplate.query(
                "CALL sp_bos_odalar(?, ?, ?, ?)",
                (rs, rowNum) -> rs.getInt("oda_id"),
                Date.valueOf(giris),
                Date.valueOf(cikis),
                null,
                2
        );

        MvcResult res = mockMvc.perform(get("/api/odalar/musait")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", giris.toString())
                        .param("cikis", cikis.toString())
                        .param("kisi", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].geceSayisi").value(3))
                .andExpect(jsonPath("$[0].toplamTutar").isNumber())
                .andReturn();

        JsonNode arr = objectMapper.readTree(res.getResponse().getContentAsString());
        List<Integer> actualOdaIds = new ArrayList<>();
        for (JsonNode item : arr) {
            actualOdaIds.add(item.get("odaId").asInt());
        }
        assertThat(actualOdaIds).containsExactlyElementsOf(expectedOdaIds);
        assertThat(actualOdaIds).doesNotContain(18);

        mockMvc.perform(get("/api/odalar/musait")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", giris.toString())
                        .param("cikis", cikis.toString())
                        .param("odaTipiId", "2")
                        .param("kisi", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].odaTipiId").value(2))
                .andExpect(jsonPath("$[0].tipAdi").value("Deluxe"));

        mockMvc.perform(get("/api/odalar/musait")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", cikis.toString())
                        .param("cikis", giris.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_GECERSIZ_TARIH"));

        mockMvc.perform(get("/api/odalar/musait")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", giris.toString())
                        .param("cikis", giris.plusDays(31).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_SURE_ASIMI"));
    }

    @Test
    void b3FiyatUsesFnOdaUcretiAndHandlesErrors() throws Exception {
        String token = login("misafir01");

        mockMvc.perform(get("/api/odalar/1/fiyat")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", "2030-03-01")
                        .param("cikis", "2030-03-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.odaId").value(1))
                .andExpect(jsonPath("$.giris").value("2030-03-01"))
                .andExpect(jsonPath("$.cikis").value("2030-03-04"))
                .andExpect(jsonPath("$.geceSayisi").value(3))
                .andExpect(jsonPath("$.toplamTutar").value(4500.00));

        mockMvc.perform(get("/api/odalar/9999/fiyat")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", "2030-03-01")
                        .param("cikis", "2030-03-04"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.kod").value("ERR_ODA_BULUNAMADI"));

        mockMvc.perform(get("/api/odalar/1/fiyat")
                        .header("Authorization", "Bearer " + token)
                        .param("giris", "2030-03-04")
                        .param("cikis", "2030-03-04"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_GECERSIZ_TARIH"));
    }

    @Test
    void b4b5b6ReservationCreateConflictListAndCancelFlow() throws Exception {
        String misafir1Token = login("misafir01");
        String misafir2Token = login("misafir02");
        String resepsiyonToken = login("resepsiyon1");

        LocalDate giris = LocalDate.now().plusDays(65);
        LocalDate cikis = giris.plusDays(3);

        String createBody = """
                {
                  "odaId": 15,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 2
                }
                """.formatted(giris, cikis);

        MvcResult createRes = mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.misafirId").value(1))
                .andExpect(jsonPath("$.misafirAdSoyad").value("Ahmet Aydın"))
                .andExpect(jsonPath("$.misafirEposta").value("misafir01@ornek.com"))
                .andExpect(jsonPath("$.odaId").value(15))
                .andExpect(jsonPath("$.odaNo").value("305"))
                .andExpect(jsonPath("$.tipAdi").value("Deluxe"))
                .andExpect(jsonPath("$.geceSayisi").value(3))
                .andExpect(jsonPath("$.kisiSayisi").value(2))
                .andExpect(jsonPath("$.durum").value("BEKLEMEDE"))
                .andExpect(jsonPath("$.odaTutari").isNumber())
                .andExpect(jsonPath("$.konaklamaId").isEmpty())
                .andReturn();

        int rezId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("id")
                .asInt();

        // B4 çakışma -> 409 ERR_CAKISMA
        String overlapBody = """
                {
                  "odaId": 15,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 2
                }
                """.formatted(giris.plusDays(1), cikis.plusDays(1));

        mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlapBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_CAKISMA"));

        // B4 bitişik tarih -> 201 (K1 yarı-açık aralık)
        String adjacentBody = """
                {
                  "odaId": 15,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 1
                }
                """.formatted(cikis, cikis.plusDays(2));

        mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adjacentBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.misafirId").value(2));

        // B4 kapasite aşımı -> 400 ERR_KAPASITE_ASIMI (oda 1 Standart, kapasite 2)
        String overCapacityBody = """
                {
                  "odaId": 1,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 3
                }
                """.formatted(giris.plusDays(10), giris.plusDays(12));

        mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overCapacityBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_KAPASITE_ASIMI"));

        // B4 bakımdaki oda -> 409 ERR_ODA_BAKIMDA (oda 18 BAKIMDA)
        String maintenanceBody = """
                {
                  "odaId": 18,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 2
                }
                """.formatted(giris.plusDays(10), giris.plusDays(12));

        mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maintenanceBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_ODA_BAKIMDA"));

        // B4 geçmiş giriş tarihi -> 400 ERR_DOGRULAMA (K13)
        String pastBody = """
                {
                  "odaId": 15,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 1
                }
                """.formatted(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));

        mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pastBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_DOGRULAMA"))
                .andExpect(jsonPath("$.alanHatalari[0].alan").value("girisTarihi"));

        // B4 rol kısıtı: RESEPSIYON oluşturamaz -> 403
        mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + resepsiyonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        // B5 rezervasyonlarım -> yeni rezervasyon en üstte ve yalnız misafir01 kayıtları
        MvcResult mineRes = mockMvc.perform(get("/api/rezervasyonlar/benim")
                        .header("Authorization", "Bearer " + misafir1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(rezId))
                .andReturn();

        JsonNode mineArr = objectMapper.readTree(mineRes.getResponse().getContentAsString());
        assertThat(mineArr.size()).isGreaterThanOrEqualTo(1);
        for (JsonNode item : mineArr) {
            assertThat(item.get("misafirId").asInt()).isEqualTo(1);
        }

        // B5 rol kısıtı: RESEPSIYON -> 403
        mockMvc.perform(get("/api/rezervasyonlar/benim")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        // B6 başkasının rezervasyonunu iptal -> 403 ERR_YETKISIZ (K14)
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + misafir2Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));

        // B6 kendi rezervasyonunu iptal -> 200 IPTAL + islem_log UPDATE kaydı
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + misafir1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rezId))
                .andExpect(jsonPath("$.durum").value("IPTAL"));

        Integer updateLogCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM islem_log WHERE tablo_adi = 'rezervasyon' AND islem = 'UPDATE' AND kayit_id = ?",
                Integer.class,
                rezId
        );
        assertThat(updateLogCount).isGreaterThanOrEqualTo(1);

        // B6 zaten iptal edilmiş rezervasyon -> 409 ERR_IPTAL_EDILEMEZ
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + misafir1Token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_IPTAL_EDILEMEZ"));
    }

    @Test
    void b6GuestCannotCancelSameDayCheckinButReceptionCan() throws Exception {
        String misafir1Token = login("misafir01");
        String resepsiyonToken = login("resepsiyon1");

        LocalDate today = LocalDate.now();
        String sameDayBody = """
                {
                  "odaId": 16,
                  "girisTarihi": "%s",
                  "cikisTarihi": "%s",
                  "kisiSayisi": 2
                }
                """.formatted(today, today.plusDays(2));

        MvcResult createRes = mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafir1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sameDayBody))
                .andExpect(status().isCreated())
                .andReturn();

        int rezId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("id")
                .asInt();

        // K14: Misafir giriş günü gelmiş rezervasyonu iptal edemez -> 409 ERR_IPTAL_EDILEMEZ
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + misafir1Token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_IPTAL_EDILEMEZ"));

        // K14: Resepsiyon konaklaması başlamamış rezervasyonu iptal edebilir -> 200 IPTAL
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("IPTAL"));
    }

    @Test
    void b7GecmisKonaklamalarReturnsClosedStaysOrderedDesc() throws Exception {
        String misafir1Token = login("misafir01");
        String resepsiyonToken = login("resepsiyon1");

        Integer expectedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM v_misafir_gecmis WHERE misafir_id = 1",
                Integer.class
        );
        assertThat(expectedCount).isGreaterThan(0);

        MvcResult res = mockMvc.perform(get("/api/konaklamalar/gecmis")
                        .header("Authorization", "Bearer " + misafir1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(expectedCount))
                .andExpect(jsonPath("$[0].konaklamaId").isNumber())
                .andExpect(jsonPath("$[0].rezervasyonId").isNumber())
                .andExpect(jsonPath("$[0].odaNo").isNotEmpty())
                .andExpect(jsonPath("$[0].tipAdi").isNotEmpty())
                .andExpect(jsonPath("$[0].girisZamani").isNotEmpty())
                .andExpect(jsonPath("$[0].cikisZamani").isNotEmpty())
                .andExpect(jsonPath("$[0].odaTutari").isNumber())
                .andExpect(jsonPath("$[0].hizmetTutari").isNumber())
                .andExpect(jsonPath("$[0].odenenTutar").isNumber())
                .andReturn();

        JsonNode arr = objectMapper.readTree(res.getResponse().getContentAsString());
        LocalDateTime previousCikis = null;
        for (JsonNode item : arr) {
            LocalDateTime currentCikis = LocalDateTime.parse(item.get("cikisZamani").asText());
            if (previousCikis != null) {
                assertThat(currentCikis).isBeforeOrEqualTo(previousCikis);
            }
            previousCikis = currentCikis;
        }

        // B7 rol kısıtı: RESEPSIYON -> 403
        mockMvc.perform(get("/api/konaklamalar/gecmis")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.kod").value("ERR_YETKISIZ"));
    }
}
