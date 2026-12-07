package com.otel.service.admin;

import com.otel.dao.EkHizmetDao;
import com.otel.dto.request.EkHizmetRequest;
import com.otel.dto.response.EkHizmetDto;
import com.otel.exception.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EkHizmetService {

    private final EkHizmetDao ekHizmetDao;

    public EkHizmetService(EkHizmetDao ekHizmetDao) {
        this.ekHizmetDao = ekHizmetDao;
    }

    @Transactional(readOnly = true)
    public List<EkHizmetDto> list() {
        return ekHizmetDao.findAll();
    }

    @Transactional
    public EkHizmetDto create(EkHizmetRequest req) {
        Integer id = ekHizmetDao.insert(req.hizmetAdi().trim(), req.birimFiyat());
        return ekHizmetDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Ek hizmet bulunamadı: #" + id));
    }

    @Transactional
    public EkHizmetDto update(Integer id, EkHizmetRequest req) {
        int updated = ekHizmetDao.update(id, req.hizmetAdi().trim(), req.birimFiyat());
        if (updated == 0) {
            throw new NotFoundException("Ek hizmet bulunamadı: #" + id);
        }
        return ekHizmetDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Ek hizmet bulunamadı: #" + id));
    }

    @Transactional
    public void delete(Integer id) {
        int deleted = ekHizmetDao.delete(id);
        if (deleted == 0) {
            throw new NotFoundException("Ek hizmet bulunamadı: #" + id);
        }
    }
}
