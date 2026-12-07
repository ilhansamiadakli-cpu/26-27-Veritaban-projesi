package com.otel.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.otel.dao.ViewDao;
import com.otel.dto.response.RezervasyonDto;
import com.otel.entity.enums.RezervasyonDurum;
import com.otel.mail.MailService;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

class MailServiceTest {

    private static final String FROM = "Otel Rezervasyon <rezervasyon@otel.local>";

    private static RezervasyonDto sampleRezervasyon() {
        return new RezervasyonDto(
                203,
                1,
                "Ahmet Aydın",
                "misafir01@ornek.com",
                15,
                "305",
                "Deluxe",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 13),
                3,
                2,
                RezervasyonDurum.ONAYLI,
                LocalDateTime.of(2026, 12, 4, 16, 2, 11),
                new BigDecimal("7500.00"),
                null
        );
    }

    @Test
    void onayMailiGonderSendsHtmlEmailWithExpectedContent() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ViewDao viewDao = mock(ViewDao.class);
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));

        when(viewDao.findRezervasyonDetayById(203)).thenReturn(Optional.of(sampleRezervasyon()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        MailService mailService = new MailService(mailSender, viewDao, FROM, true);
        mailService.onayMailiGonder(203);

        verify(mailSender).send(mimeMessage);
        assertThat(mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString())
                .isEqualTo("misafir01@ornek.com");
        assertThat(mimeMessage.getSubject()).isEqualTo("Rezervasyonunuz onaylandı – #203");

        String body = mimeMessage.getContent().toString();
        assertThat(body)
                .contains("Ahmet Aydın")
                .contains("#203")
                .contains("305")
                .contains("Deluxe")
                .contains("10.12.2026")
                .contains("13.12.2026")
                .contains("3 gece")
                .contains("7.500,00 ₺")
                .contains("Giriş saati 14:00, çıkış saati 11:00");
    }

    @Test
    void onayMailiGonderSkipsWhenDisabled() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ViewDao viewDao = mock(ViewDao.class);

        MailService mailService = new MailService(mailSender, viewDao, FROM, false);
        mailService.onayMailiGonder(203);

        verifyNoInteractions(mailSender, viewDao);
    }

    @Test
    void onayMailiGonderSwallowsSmtpException() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ViewDao viewDao = mock(ViewDao.class);
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));

        when(viewDao.findRezervasyonDetayById(203)).thenReturn(Optional.of(sampleRezervasyon()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP sunucusu kapalı"))
                .when(mailSender).send(any(MimeMessage.class));

        MailService mailService = new MailService(mailSender, viewDao, FROM, true);
        assertDoesNotThrow(() -> mailService.onayMailiGonder(203));
        verify(mailSender).send(mimeMessage);
    }

    @Test
    void onayMailiGonderDoesNothingWhenReservationNotFound() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ViewDao viewDao = mock(ViewDao.class);

        when(viewDao.findRezervasyonDetayById(9999)).thenReturn(Optional.empty());

        MailService mailService = new MailService(mailSender, viewDao, FROM, true);
        assertDoesNotThrow(() -> mailService.onayMailiGonder(9999));
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void maskEmailMasksLocalPart() {
        assertThat(MailService.maskEmail("misafir01@ornek.com")).isEqualTo("m***@ornek.com");
        assertThat(MailService.maskEmail("a@b.com")).isEqualTo("a***@b.com");
        assertThat(MailService.maskEmail("")).isEqualTo("***");
        assertThat(MailService.maskEmail(null)).isEqualTo("***");
    }
}
