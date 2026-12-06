package com.otel.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class AuthIT extends AbstractIT {

    @Test
    void registerLoginAndMeFlowSucceeds() throws Exception {
        String registerBody = """
                {
                  "kullaniciAdi": "Yeni.Misafir1",
                  "sifre": "Sifre123!",
                  "ad": "İlhan",
                  "soyad": "Kaya",
                  "kimlikTuru": "TC",
                  "kimlikNo": "23456789012",
                  "telefon": "05321234567",
                  "eposta": "Yeni.Misafir1@Ornek.COM",
                  "dogumTarihi": "2000-05-14"
                }
                """;

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenTipi").value("Bearer"))
                .andExpect(jsonPath("$.bitisZamani").isNotEmpty())
                .andExpect(jsonPath("$.kullanici.kullaniciAdi").value("yeni.misafir1"))
                .andExpect(jsonPath("$.kullanici.rol").value("MISAFIR"))
                .andExpect(jsonPath("$.kullanici.misafirId").isNumber())
                .andExpect(jsonPath("$.kullanici.personelId").isEmpty())
                .andExpect(jsonPath("$.kullanici.adSoyad").value("İlhan Kaya"))
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String regToken = regJson.get("token").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + regToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kullaniciAdi").value("yeni.misafir1"))
                .andExpect(jsonPath("$.rol").value("MISAFIR"))
                .andExpect(jsonPath("$.adSoyad").value("İlhan Kaya"));

        String loginBody = """
                {
                  "kullaniciAdi": "YENI.MISAFIR1",
                  "sifre": "Sifre123!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.kullanici.kullaniciAdi").value("yeni.misafir1"));
    }

    @Test
    void registerDuplicateUsernameReturns409AndRollsBackMisafir() throws Exception {
        Integer misafirCountBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM misafir", Integer.class);

        String duplicateUsernameBody = """
                {
                  "kullaniciAdi": "misafir01",
                  "sifre": "Sifre123!",
                  "ad": "Deneme",
                  "soyad": "Kullanici",
                  "kimlikTuru": "TC",
                  "kimlikNo": "34567890123",
                  "telefon": "05329876543",
                  "eposta": "benzersiz.rollback@ornek.com",
                  "dogumTarihi": "1995-03-10"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateUsernameBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kod").value("ERR_TEKRAR_KAYIT"));

        Integer misafirCountAfter = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM misafir", Integer.class);
        assertThat(misafirCountAfter).isEqualTo(misafirCountBefore);
    }

    @Test
    void registerUnderageGuestReturns400() throws Exception {
        LocalDate seventeenYearsAgo = LocalDate.now().minusYears(17);
        String body = """
                {
                  "kullaniciAdi": "genc_misafir",
                  "sifre": "Sifre123!",
                  "ad": "Genç",
                  "soyad": "Misafir",
                  "kimlikTuru": "TC",
                  "kimlikNo": "45678901234",
                  "telefon": "05331112233",
                  "eposta": "genc.misafir@ornek.com",
                  "dogumTarihi": "%s"
                }
                """.formatted(seventeenYearsAgo);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kod").value("ERR_DOGRULAMA"))
                .andExpect(jsonPath("$.alanHatalari[0].alan").value("dogumTarihi"));
    }

    @Test
    void loginWithSeedUsersReturnsValidJwtForAllRoles() throws Exception {
        String[][] users = {
                {"misafir01", "MISAFIR"},
                {"resepsiyon1", "RESEPSIYON"},
                {"yonetici", "YONETICI"}
        };

        for (String[] user : users) {
            String loginBody = """
                    {
                      "kullaniciAdi": "%s",
                      "sifre": "Sifre123!"
                    }
                    """.formatted(user[0]);

            MvcResult result = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").isNotEmpty())
                    .andExpect(jsonPath("$.kullanici.kullaniciAdi").value(user[0]))
                    .andExpect(jsonPath("$.kullanici.rol").value(user[1]))
                    .andReturn();

            String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.kullaniciAdi").value(user[0]))
                    .andExpect(jsonPath("$.rol").value(user[1]));
        }
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        String body = """
                {
                  "kullaniciAdi": "misafir01",
                  "sifre": "YanlisSifre1!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.kod").value("ERR_KIMLIK"));
    }

    @Test
    void meWithoutTokenOrWithInvalidTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.kod").value("ERR_KIMLIK"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer gecersiz.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.kod").value("ERR_KIMLIK"));
    }
}
