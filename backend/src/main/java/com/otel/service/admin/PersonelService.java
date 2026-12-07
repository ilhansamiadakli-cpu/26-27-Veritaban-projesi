package com.otel.service.admin;

import com.otel.dao.PersonelDao;
import com.otel.dto.request.PersonelHesapRequest;
import com.otel.dto.request.PersonelRequest;
import com.otel.dto.response.PersonelDto;
import com.otel.entity.enums.Gorev;
import com.otel.entity.enums.Rol;
import com.otel.exception.AlanHatasi;
import com.otel.exception.FieldValidationException;
import com.otel.exception.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PersonelService {

    private final PersonelDao personelDao;
    private final PasswordEncoder passwordEncoder;

    public PersonelService(PersonelDao personelDao, PasswordEncoder passwordEncoder) {
        this.personelDao = personelDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<PersonelDto> list() {
        return personelDao.findAll(null);
    }

    @Transactional
    public PersonelDto create(PersonelRequest req) {
        validateAccountRules(req.gorev(), req.hesap());

        Integer personelId = personelDao.insertPersonel(
                req.ad().trim(),
                req.soyad().trim(),
                req.gorev(),
                req.iseGirisTarihi()
        );

        if (req.hesap() != null) {
            String kullaniciAdi = req.hesap().kullaniciAdi().trim().toLowerCase(Locale.ROOT);
            String sifreHash = passwordEncoder.encode(req.hesap().sifre());
            personelDao.insertPersonelKullanici(kullaniciAdi, sifreHash, req.hesap().rol(), personelId);
        }

        return personelDao.findById(personelId)
                .orElseThrow(() -> new NotFoundException("Personel bulunamadı: #" + personelId));
    }

    @Transactional
    public PersonelDto update(Integer id, PersonelRequest req) {
        int updated = personelDao.updatePersonel(
                id,
                req.ad().trim(),
                req.soyad().trim(),
                req.gorev(),
                req.iseGirisTarihi()
        );
        if (updated == 0) {
            throw new NotFoundException("Personel bulunamadı: #" + id);
        }
        return personelDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Personel bulunamadı: #" + id));
    }

    @Transactional
    public void delete(Integer id) {
        personelDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Personel bulunamadı: #" + id));
        personelDao.deleteKullaniciByPersonelId(id);
        personelDao.deletePersonel(id);
    }

    private static void validateAccountRules(Gorev gorev, PersonelHesapRequest hesap) {
        if (hesap == null) {
            return;
        }
        List<AlanHatasi> errors = new ArrayList<>();
        if (gorev == Gorev.KAT_GOREVLISI) {
            errors.add(new AlanHatasi("hesap", "Kat görevlisi için kullanıcı hesabı oluşturulamaz."));
        }
        if (hesap.rol() != Rol.RESEPSIYON && hesap.rol() != Rol.YONETICI) {
            errors.add(new AlanHatasi("hesap.rol", "Personel hesabı rolü RESEPSIYON veya YONETICI olmalıdır."));
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
    }
}
