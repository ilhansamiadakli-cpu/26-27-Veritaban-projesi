package com.otel.service;

import com.otel.dao.RezervasyonDao;
import com.otel.dao.ViewDao;
import com.otel.dto.request.RezervasyonOlusturRequest;
import com.otel.dto.response.RezervasyonDto;
import com.otel.entity.enums.RezervasyonDurum;
import com.otel.entity.enums.Rol;
import com.otel.exception.AlanHatasi;
import com.otel.exception.BusinessException;
import com.otel.exception.ErrorCode;
import com.otel.exception.FieldValidationException;
import com.otel.exception.NotFoundException;
import com.otel.mail.RezervasyonOnaylandiEvent;
import com.otel.security.AppPrincipal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RezervasyonService {

    private final RezervasyonDao rezervasyonDao;
    private final ViewDao viewDao;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    public RezervasyonService(
            RezervasyonDao rezervasyonDao,
            ViewDao viewDao,
            Clock clock,
            ApplicationEventPublisher eventPublisher) {
        this.rezervasyonDao = rezervasyonDao;
        this.viewDao = viewDao;
        this.clock = clock;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RezervasyonDto create(RezervasyonOlusturRequest req, AppPrincipal principal) {
        if (principal.misafirId() == null) {
            throw new AccessDeniedException("Misafir hesabı gerekli.");
        }
        validateDates(req.girisTarihi(), req.cikisTarihi());

        Integer id = rezervasyonDao.insertRezervasyon(
                principal.misafirId(),
                req.odaId(),
                req.girisTarihi(),
                req.cikisTarihi(),
                req.kisiSayisi()
        );
        return viewDao.findRezervasyonDetayById(id)
                .orElseThrow(() -> new NotFoundException("Rezervasyon bulunamadı: #" + id));
    }

    @Transactional(readOnly = true)
    public List<RezervasyonDto> listMine(AppPrincipal principal) {
        if (principal.misafirId() == null) {
            throw new AccessDeniedException("Misafir hesabı gerekli.");
        }
        return viewDao.findRezervasyonDetayByMisafirId(principal.misafirId());
    }

    @Transactional(readOnly = true)
    public List<RezervasyonDto> listFiltered(RezervasyonDurum durum, LocalDate tarih) {
        return viewDao.findRezervasyonDetayFiltered(durum, tarih);
    }

    @Transactional(readOnly = true)
    public RezervasyonDto getById(Integer rezervasyonId, AppPrincipal principal) {
        RezervasyonDto existing = viewDao.findRezervasyonDetayById(rezervasyonId)
                .orElseThrow(() -> new NotFoundException("Rezervasyon bulunamadı: #" + rezervasyonId));

        if (principal.rol() == Rol.MISAFIR
                && (principal.misafirId() == null || !principal.misafirId().equals(existing.misafirId()))) {
            throw new AccessDeniedException("Başka bir misafirin rezervasyonunu görüntüleyemezsiniz.");
        }
        return existing;
    }

    @Transactional
    public RezervasyonDto approve(Integer rezervasyonId) {
        RezervasyonDto existing = viewDao.findRezervasyonDetayById(rezervasyonId)
                .orElseThrow(() -> new NotFoundException("Rezervasyon bulunamadı: #" + rezervasyonId));

        if (existing.durum() != RezervasyonDurum.BEKLEMEDE) {
            throw new BusinessException(ErrorCode.ERR_DURUM_GECISI);
        }

        rezervasyonDao.approveRezervasyon(rezervasyonId);
        eventPublisher.publishEvent(new RezervasyonOnaylandiEvent(rezervasyonId));
        return viewDao.findRezervasyonDetayById(rezervasyonId)
                .orElseThrow(() -> new NotFoundException("Rezervasyon bulunamadı: #" + rezervasyonId));
    }

    @Transactional
    public RezervasyonDto cancel(Integer rezervasyonId, AppPrincipal principal) {
        RezervasyonDto existing = viewDao.findRezervasyonDetayById(rezervasyonId)
                .orElseThrow(() -> new NotFoundException("Rezervasyon bulunamadı: #" + rezervasyonId));

        if (principal.rol() == Rol.MISAFIR) {
            if (principal.misafirId() == null || !principal.misafirId().equals(existing.misafirId())) {
                throw new AccessDeniedException("Başka bir misafirin rezervasyonunu iptal edemezsiniz.");
            }
            LocalDate today = LocalDate.now(clock);
            if (!existing.girisTarihi().isAfter(today)) {
                throw new BusinessException(ErrorCode.ERR_IPTAL_EDILEMEZ);
            }
        }

        boolean cancellableStatus = existing.durum() == RezervasyonDurum.BEKLEMEDE
                || existing.durum() == RezervasyonDurum.ONAYLI;
        if (!cancellableStatus || existing.konaklamaId() != null) {
            throw new BusinessException(ErrorCode.ERR_IPTAL_EDILEMEZ);
        }

        rezervasyonDao.cancelRezervasyon(rezervasyonId);
        return viewDao.findRezervasyonDetayById(rezervasyonId)
                .orElseThrow(() -> new NotFoundException("Rezervasyon bulunamadı: #" + rezervasyonId));
    }

    private void validateDates(LocalDate giris, LocalDate cikis) {
        List<AlanHatasi> errors = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);

        if (giris.isBefore(today)) {
            errors.add(new AlanHatasi("girisTarihi", "Giriş tarihi bugünden önce olamaz."));
        }
        if (!cikis.isAfter(giris)) {
            errors.add(new AlanHatasi("cikisTarihi", "Çıkış tarihi giriş tarihinden sonra olmalıdır."));
        } else if (ChronoUnit.DAYS.between(giris, cikis) > 30) {
            errors.add(new AlanHatasi("cikisTarihi", "Konaklama en fazla 30 gece olabilir."));
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
    }
}
