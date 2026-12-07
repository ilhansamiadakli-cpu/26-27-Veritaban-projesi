package com.otel.mail;

import com.otel.dao.ViewDao;
import com.otel.dto.response.RezervasyonDto;
import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private final JavaMailSender mailSender;
    private final ViewDao viewDao;
    private final String fromAddress;
    private final boolean enabled;

    public MailService(
            JavaMailSender mailSender,
            ViewDao viewDao,
            @Value("${app.mail.from:Otel Rezervasyon <rezervasyon@otel.local>}") String fromAddress,
            @Value("${app.mail.enabled:true}") boolean enabled) {
        this.mailSender = mailSender;
        this.viewDao = viewDao;
        this.fromAddress = fromAddress;
        this.enabled = enabled;
    }

    public void onayMailiGonder(Integer rezervasyonId) {
        if (!enabled) {
            return;
        }
        try {
            Optional<RezervasyonDto> maybeRez = viewDao.findRezervasyonDetayById(rezervasyonId);
            if (maybeRez.isEmpty()) {
                log.error("event=MAIL_FAILED rezervasyonId={} hata=RezervasyonNotFound", rezervasyonId);
                return;
            }
            RezervasyonDto rez = maybeRez.get();
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(rez.misafirEposta());
            helper.setSubject("Rezervasyonunuz onaylandı – #" + rez.id());
            helper.setText(buildApprovalHtml(rez), true);

            mailSender.send(mimeMessage);
            log.info("event=MAIL_SENT rezervasyonId={} alici={}",
                    rezervasyonId, maskEmail(rez.misafirEposta()));
        } catch (Exception ex) {
            log.error("event=MAIL_FAILED rezervasyonId={} hata={}",
                    rezervasyonId, ex.getClass().getSimpleName());
        }
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "***";
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }

    private static String buildApprovalHtml(RezervasyonDto rez) {
        String giris = rez.girisTarihi().format(DATE_FORMATTER);
        String cikis = rez.cikisTarihi().format(DATE_FORMATTER);
        String tutar = formatCurrency(rez.odaTutari());

        return """
                <!DOCTYPE html>
                <html lang="tr">
                <body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.6;">
                  <h2>Rezervasyonunuz Onaylandı</h2>
                  <p>Sayın <strong>%s</strong>,</p>
                  <p><strong>#%d</strong> numaralı rezervasyonunuz onaylanmıştır. Detaylar aşağıdadır:</p>
                  <ul>
                    <li><strong>Rezervasyon No:</strong> #%d</li>
                    <li><strong>Oda:</strong> %s (%s)</li>
                    <li><strong>Giriş Tarihi:</strong> %s</li>
                    <li><strong>Çıkış Tarihi:</strong> %s</li>
                    <li><strong>Konaklama Süresi:</strong> %d gece</li>
                    <li><strong>Kişi Sayısı:</strong> %d</li>
                    <li><strong>Oda Tutarı:</strong> %s</li>
                  </ul>
                  <p>Giriş saati 14:00, çıkış saati 11:00.</p>
                  <p>İyi konaklamalar dileriz.</p>
                </body>
                </html>
                """.formatted(
                escapeHtml(rez.misafirAdSoyad()),
                rez.id(),
                rez.id(),
                escapeHtml(rez.odaNo()),
                escapeHtml(rez.tipAdi()),
                giris,
                cikis,
                rez.geceSayisi(),
                rez.kisiSayisi(),
                tutar
        );
    }

    private static String formatCurrency(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(TR_LOCALE);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(amount) + " ₺";
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
