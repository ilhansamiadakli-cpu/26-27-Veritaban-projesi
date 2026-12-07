package com.otel.service;

import com.otel.dao.PersonelDao;
import com.otel.dao.TemizlikDao;
import com.otel.dto.request.TemizlikKaydiOlusturRequest;
import com.otel.dto.response.TemizlikKaydiDto;
import com.otel.entity.enums.Gorev;
import com.otel.entity.enums.OdaDurum;
import com.otel.exception.AlanHatasi;
import com.otel.exception.BusinessException;
import com.otel.exception.ErrorCode;
import com.otel.exception.FieldValidationException;
import com.otel.exception.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TemizlikService {

    private final TemizlikDao temizlikDao;
    private final PersonelDao personelDao;

    public TemizlikService(TemizlikDao temizlikDao, PersonelDao personelDao) {
        this.temizlikDao = temizlikDao;
        this.personelDao = personelDao;
    }

    @Transactional
    public TemizlikKaydiDto create(TemizlikKaydiOlusturRequest req) {
        temizlikDao.findOdaDurumByOdaId(req.odaId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));

        Gorev gorev = personelDao.findGorevById(req.personelId())
                .orElseThrow(() -> new NotFoundException("Personel bulunamadı: #" + req.personelId()));

        if (gorev != Gorev.KAT_GOREVLISI) {
            throw new FieldValidationException(List.of(
                    new AlanHatasi("personelId", "Temizlik kaydı için yalnızca kat görevlisi seçilebilir.")
            ));
        }

        Integer id = temizlikDao.insertTemizlikKaydi(req.odaId(), req.personelId(), req.durum());
        OdaDurum guncelDurum = temizlikDao.findOdaDurumByOdaId(req.odaId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ERR_ODA_BULUNAMADI));
        return new TemizlikKaydiDto(id, req.odaId(), guncelDurum);
    }
}
