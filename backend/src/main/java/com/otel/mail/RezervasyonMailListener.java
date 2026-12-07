package com.otel.mail;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RezervasyonMailListener {

    private final MailService mailService;

    public RezervasyonMailListener(MailService mailService) {
        this.mailService = mailService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRezervasyonOnaylandi(RezervasyonOnaylandiEvent event) {
        mailService.onayMailiGonder(event.rezervasyonId());
    }
}
