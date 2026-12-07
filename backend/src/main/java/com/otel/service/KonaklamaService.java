package com.otel.service;

import com.otel.dao.EkHizmetDao;
import com.otel.dao.KonaklamaDao;
import com.otel.dao.ProcedureDao;
import com.otel.dao.ViewDao;
import com.otel.dto.request.CheckinRequest;
import com.otel.dto.request.CheckoutRequest;
import com.otel.dto.request.KonaklamaHizmetEkleRequest;
import com.otel.dto.response.CheckinDto;
import com.otel.dto.response.CheckoutDto;
import com.otel.dto.response.EkHizmetDto;
import com.otel.dto.response.GecmisKonaklamaDto;
import com.otel.dto.response.HesapDto;
import com.otel.dto.response.KonaklamaHizmetDto;
import com.otel.entity.enums.OdaDurum;
import com.otel.exception.BusinessException;
import com.otel.exception.ErrorCode;
import com.otel.exception.NotFoundException;
import com.otel.exception.SqlErrorTranslator;
import com.otel.exception.TranslatedError;
import com.otel.security.AppPrincipal;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KonaklamaService {

    private static final Logger log = LoggerFactory.getLogger(KonaklamaService.class);

    private final ViewDao viewDao;
    private final ProcedureDao procedureDao;
    private final KonaklamaDao konaklamaDao;
    private final EkHizmetDao ekHizmetDao;
    private final SqlErrorTranslator sqlErrorTranslator;

    public KonaklamaService(
            ViewDao viewDao,
            ProcedureDao procedureDao,
            KonaklamaDao konaklamaDao,
            EkHizmetDao ekHizmetDao,
            SqlErrorTranslator sqlErrorTranslator) {
        this.viewDao = viewDao;
        this.procedureDao = procedureDao;
        this.konaklamaDao = konaklamaDao;
        this.ekHizmetDao = ekHizmetDao;
        this.sqlErrorTranslator = sqlErrorTranslator;
    }

    @Transactional(readOnly = true)
    public List<GecmisKonaklamaDto> listGuestHistory(AppPrincipal principal) {
        if (principal.misafirId() == null) {
            throw new AccessDeniedException("Misafir hesabı gerekli.");
        }
        return viewDao.findMisafirGecmisByMisafirId(principal.misafirId());
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public CheckinDto checkin(CheckinRequest req, AppPrincipal principal) {
        Integer personelId = requirePersonelId(principal);
        long startNanos = System.nanoTime();
        log.info("event=TX_BEGIN op=checkin rezervasyonId={} personelId={}",
                req.rezervasyonId(), personelId);
        try {
            Integer konaklamaId = procedureDao.checkin(req.rezervasyonId(), personelId);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            log.info("event=TX_COMMIT op=checkin rezervasyonId={} konaklamaId={} ms={}",
                    req.rezervasyonId(), konaklamaId, elapsedMs);
            String odaNo = konaklamaDao.findOdaNoByKonaklamaId(konaklamaId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ERR_KONAKLAMA_BULUNAMADI));
            return new CheckinDto(konaklamaId, req.rezervasyonId(), odaNo);
        } catch (DataAccessException ex) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            Optional<TranslatedError> err = sqlErrorTranslator.translate(ex);
            log.warn("event=TX_ROLLBACK op=checkin rezervasyonId={} errno={} kod={} ms={}",
                    req.rezervasyonId(),
                    err.map(TranslatedError::errno).orElse(0),
                    err.map(e -> e.errorCode().name()).orElse(ErrorCode.ERR_SUNUCU.name()),
                    elapsedMs);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<KonaklamaHizmetDto> listServices(Integer konaklamaId) {
        if (!konaklamaDao.existsById(konaklamaId)) {
            throw new BusinessException(ErrorCode.ERR_KONAKLAMA_BULUNAMADI);
        }
        return konaklamaDao.findHizmetlerByKonaklamaId(konaklamaId);
    }

    @Transactional
    public KonaklamaHizmetDto addService(Integer konaklamaId, KonaklamaHizmetEkleRequest req) {
        if (!konaklamaDao.existsById(konaklamaId)) {
            throw new BusinessException(ErrorCode.ERR_KONAKLAMA_BULUNAMADI);
        }
        EkHizmetDto ekHizmet = ekHizmetDao.findById(req.ekHizmetId())
                .orElseThrow(() -> new NotFoundException("Ek hizmet bulunamadı: #" + req.ekHizmetId()));

        Integer id = konaklamaDao.insertKonaklamaHizmeti(
                konaklamaId, ekHizmet.id(), req.adet(), ekHizmet.birimFiyat());
        return konaklamaDao.findHizmetById(id)
                .orElseThrow(() -> new NotFoundException("Konaklama hizmeti bulunamadı: #" + id));
    }

    public HesapDto getAccount(Integer konaklamaId) {
        return procedureDao.konaklamaTutar(konaklamaId);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public CheckoutDto checkout(Integer konaklamaId, CheckoutRequest req, AppPrincipal principal) {
        Integer personelId = requirePersonelId(principal);
        long startNanos = System.nanoTime();
        log.info("event=TX_BEGIN op=checkout konaklamaId={} personelId={} tutar={} odemeTuru={}",
                konaklamaId, personelId, req.tutar(), req.odemeTuru());
        try {
            Integer odemeId = procedureDao.checkout(
                    konaklamaId, personelId, req.tutar(), req.odemeTuru());
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            log.info("event=TX_COMMIT op=checkout konaklamaId={} odemeId={} ms={}",
                    konaklamaId, odemeId, elapsedMs);
            OdaDurum odaDurumu = konaklamaDao.findOdaDurumByKonaklamaId(konaklamaId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ERR_KONAKLAMA_BULUNAMADI));
            return new CheckoutDto(konaklamaId, odemeId, req.tutar(), req.odemeTuru(), odaDurumu);
        } catch (DataAccessException ex) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            Optional<TranslatedError> err = sqlErrorTranslator.translate(ex);
            log.warn("event=TX_ROLLBACK op=checkout konaklamaId={} errno={} kod={} ms={}",
                    konaklamaId,
                    err.map(TranslatedError::errno).orElse(0),
                    err.map(e -> e.errorCode().name()).orElse(ErrorCode.ERR_SUNUCU.name()),
                    elapsedMs);
            throw ex;
        }
    }

    private static Integer requirePersonelId(AppPrincipal principal) {
        if (principal.personelId() == null) {
            throw new AccessDeniedException("Personel hesabı gerekli.");
        }
        return principal.personelId();
    }
}
