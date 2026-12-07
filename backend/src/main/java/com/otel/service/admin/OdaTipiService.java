package com.otel.service.admin;

import com.otel.dao.OdaTipiDao;
import com.otel.dto.request.OdaTipiRequest;
import com.otel.dto.response.OdaTipiDto;
import com.otel.exception.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OdaTipiService {

    private final OdaTipiDao odaTipiDao;

    public OdaTipiService(OdaTipiDao odaTipiDao) {
        this.odaTipiDao = odaTipiDao;
    }

    @Transactional(readOnly = true)
    public List<OdaTipiDto> list() {
        return odaTipiDao.findAllOdaTipleri();
    }

    @Transactional
    public OdaTipiDto create(OdaTipiRequest req) {
        String aciklama = req.aciklama() != null ? req.aciklama().trim() : null;
        Integer id = odaTipiDao.insert(req.tipAdi().trim(), req.kapasite(), aciklama, req.temelFiyat());
        return odaTipiDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Oda tipi bulunamadı: #" + id));
    }

    @Transactional
    public OdaTipiDto update(Integer id, OdaTipiRequest req) {
        String aciklama = req.aciklama() != null ? req.aciklama().trim() : null;
        int updated = odaTipiDao.update(id, req.tipAdi().trim(), req.kapasite(), aciklama, req.temelFiyat());
        if (updated == 0) {
            throw new NotFoundException("Oda tipi bulunamadı: #" + id);
        }
        return odaTipiDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Oda tipi bulunamadı: #" + id));
    }

    @Transactional
    public void delete(Integer id) {
        int deleted = odaTipiDao.delete(id);
        if (deleted == 0) {
            throw new NotFoundException("Oda tipi bulunamadı: #" + id);
        }
    }
}
