package com.otel.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDate;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

@TestPropertySource(properties = {
        "app.mail.enabled=true",
        "management.health.mail.enabled=false"
})
class MailIT extends AbstractIT {

    @MockitoBean
    private JavaMailSender javaMailSender;

    @BeforeEach
    void resetMailMock() {
        reset(javaMailSender);
    }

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

    private int createFuturePendingReservation(String misafirToken, int daysOffset) throws Exception {
        LocalDate giris = LocalDate.now().plusDays(daysOffset);
        MvcResult res = mockMvc.perform(post("/api/rezervasyonlar")
                        .header("Authorization", "Bearer " + misafirToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "odaId": 13,
                                  "girisTarihi": "%s",
                                  "cikisTarihi": "%s",
                                  "kisiSayisi": 2
                                }
                                """.formatted(giris, giris.plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asInt();
    }

    @Test
    void approveTriggersAsyncConfirmationEmailAfterCommit() throws Exception {
        String misafirToken = login("misafir01");
        String resepsiyonToken = login("resepsiyon1");
        int rezId = createFuturePendingReservation(misafirToken, 150);

        when(javaMailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/onayla")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rezId))
                .andExpect(jsonPath("$.durum").value("ONAYLI"));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, timeout(3000).times(1)).send(captor.capture());

        MimeMessage sent = captor.getValue();
        assertThat(sent.getRecipients(Message.RecipientType.TO)[0].toString())
                .isEqualTo("misafir01@ornek.com");
        assertThat(sent.getSubject()).isEqualTo("Rezervasyonunuz onaylandı – #" + rezId);
        assertThat(sent.getContent().toString()).contains("Giriş saati 14:00, çıkış saati 11:00");

        // Test sonrası temizlik
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk());
    }

    @Test
    void smtpFailureDoesNotRollBackReservationApproval() throws Exception {
        String misafirToken = login("misafir01");
        String resepsiyonToken = login("resepsiyon1");
        int rezId = createFuturePendingReservation(misafirToken, 160);

        when(javaMailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("SMTP bağlantısı reddedildi"))
                .when(javaMailSender).send(any(MimeMessage.class));

        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/onayla")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rezId))
                .andExpect(jsonPath("$.durum").value("ONAYLI"));

        verify(javaMailSender, timeout(3000).times(1)).send(any(MimeMessage.class));

        String durumInDb = jdbcTemplate.queryForObject(
                "SELECT durum FROM rezervasyon WHERE id = ?", String.class, rezId);
        assertThat(durumInDb).isEqualTo("ONAYLI");

        // Test sonrası temizlik
        mockMvc.perform(put("/api/rezervasyonlar/" + rezId + "/iptal")
                        .header("Authorization", "Bearer " + resepsiyonToken))
                .andExpect(status().isOk());
    }
}
