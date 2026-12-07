package com.otel.service.admin;

import com.otel.dao.SezonFiyatiDao;
import com.otel.dto.request.SezonFiyatiRequest;
import com.otel.dto.response.SezonFiyatiDto;
import com.otel.exception.AlanHatasi;
import com.otel.exception.FieldValidationException;
import com.otel.exception.NotFoundException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SezonFiyatiService {

    private final SezonFiyatiDao sezonFiyatiDao;

    public SezonFiyatiService(SezonFiyatiDao sezonFiyatiDao) {
        this.sezonFiyatiDao = sezonFiyatiDao;
    }

    @Transactional(readOnly = true)
    public List<SezonFiyatiDto> list() {
        return sezonFiyatiDao.findAll();
    }

    @Transactional
    public SezonFiyatiDto create(SezonFiyatiRequest req) {
        validateDateRange(req.baslangicTarihi(), req.bitisTarihi());
        Integer id = sezonFiyatiDao.insert(
                req.odaTipiId(),
                req.sezonAdi().trim(),
                req.baslangicTarihi(),
                req.bitisTarihi(),
                req.gecelikFiyat()
        );
        return sezonFiyatiDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Sezon fiyatı bulunamadı: #" + id));
    }

    @Transactional
    public SezonFiyatiDto update(Integer id, SezonFiyatiRequest req) {
        validateDateRange(req.baslangicTarihi(), req.bitisTarihi());
        int updated = sezonFiyatiDao.update(
                id,
                req.odaTipiId(),
                req.sezonAdi().trim(),
                req.baslangicTarihi(),
                req.bitisTarihi(),
                req.gecelikFiyat()
        );
        if (updated == 0) {
            throw new NotFoundException("Sezon fiyatı bulunamadı: #" + id);
        }
        return sezonFiyatiDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Sezon fiyatı bulunamadı: #" + id));
    }

    @Transactional
    public void delete(Integer id) {
        int deleted = sezonFiyatiDao.delete(id);
        if (deleted == 0) {
            throw new NotFoundException("Sezon fiyatı bulunamadı: #" + id);
        }
    }

    private static void validateDateRange(LocalDate baslangic, LocalDate bitis) {
        if (bitis.isBefore(baslangic)) {
            throw new FieldValidationException(List.of(
                    new AlanHatasi("bitisTarihi", "Bitiş tarihi başlangıç tarihinden önce olamaz.")
            ));
        }
    }
}
