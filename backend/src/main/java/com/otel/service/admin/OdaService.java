package com.otel.service.admin;

import com.otel.dao.OdaDao;
import com.otel.dto.request.OdaDurumGuncelleRequest;
import com.otel.dto.request.OdaRequest;
import com.otel.dto.response.OdaDto;
import com.otel.entity.enums.OdaDurum;
import com.otel.exception.BusinessException;
import com.otel.exception.ErrorCode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OdaService {

    private final OdaDao odaDao;

    public OdaService(OdaDao odaDao) {
        this.odaDao = odaDao;
    }

    @Transactional(readOnly = true)
    public List<OdaDto> list() {
        return odaDao.findAll();
    }

    @Transactional
    public OdaDto create(OdaRequest req) {
        Integer id = odaDao.insert(req.odaNo().trim(), req.kat(), req.odaTipiId());
        return odaDao.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));
    }

    @Transactional
    public OdaDto update(Integer id, OdaRequest req) {
        int updated = odaDao.update(id, req.odaNo().trim(), req.kat(), req.odaTipiId());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI);
        }
        return odaDao.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));
    }

    @Transactional
    public OdaDto updateDurum(Integer id, OdaDurumGuncelleRequest req) {
        odaDao.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));

        if (req.durum() != OdaDurum.BOS && req.durum() != OdaDurum.BAKIMDA) {
            throw new BusinessException(ErrorCode.ERR_DURUM_GECISI);
        }

        int updated = odaDao.updateDurumIfBosOrBakimda(id, req.durum());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.ERR_DURUM_GECISI);
        }
        return odaDao.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));
    }

    @Transactional
    public void delete(Integer id) {
        int deleted = odaDao.delete(id);
        if (deleted == 0) {
            throw new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI);
        }
    }
}
