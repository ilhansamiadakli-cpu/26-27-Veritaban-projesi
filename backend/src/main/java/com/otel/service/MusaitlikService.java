package com.otel.service;

import com.otel.dao.OdaTipiDao;
import com.otel.dao.ProcedureDao;
import com.otel.dto.response.FiyatDto;
import com.otel.dto.response.MusaitOdaDto;
import com.otel.dto.response.OdaTipiDto;
import com.otel.exception.BusinessException;
import com.otel.exception.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MusaitlikService {

    private final OdaTipiDao odaTipiDao;
    private final ProcedureDao procedureDao;

    public MusaitlikService(OdaTipiDao odaTipiDao, ProcedureDao procedureDao) {
        this.odaTipiDao = odaTipiDao;
        this.procedureDao = procedureDao;
    }

    public List<OdaTipiDto> listOdaTipleri() {
        return odaTipiDao.findAllOdaTipleri();
    }

    public List<MusaitOdaDto> findMusaitOdalar(
            LocalDate giris, LocalDate cikis, Integer odaTipiId, Integer kisi) {
        return procedureDao.bosOdalar(giris, cikis, odaTipiId, kisi);
    }

    public FiyatDto calculateFiyat(Integer odaId, LocalDate giris, LocalDate cikis) {
        Integer odaTipiId = odaTipiDao.findOdaTipiIdByOdaId(odaId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));
        BigDecimal toplam = procedureDao.odaUcreti(odaTipiId, giris, cikis);
        int geceSayisi = (int) ChronoUnit.DAYS.between(giris, cikis);
        return new FiyatDto(odaId, giris, cikis, geceSayisi, toplam);
    }
}
