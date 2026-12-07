package com.otel.service;

import com.otel.dao.EkHizmetDao;
import com.otel.dao.PersonelDao;
import com.otel.dao.ViewDao;
import com.otel.dto.response.BugunHareketDto;
import com.otel.dto.response.EkHizmetDto;
import com.otel.dto.response.OdaDurumDto;
import com.otel.dto.response.PersonelDto;
import com.otel.entity.enums.Gorev;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ResepsiyonService {

    private final ViewDao viewDao;
    private final PersonelDao personelDao;
    private final EkHizmetDao ekHizmetDao;

    public ResepsiyonService(ViewDao viewDao, PersonelDao personelDao, EkHizmetDao ekHizmetDao) {
        this.viewDao = viewDao;
        this.personelDao = personelDao;
        this.ekHizmetDao = ekHizmetDao;
    }

    public List<BugunHareketDto> listBugunHareketler() {
        return viewDao.findBugunGirisCikis();
    }

    public List<OdaDurumDto> listOdaDurumlari() {
        return viewDao.findOdaDurumlari();
    }

    public List<PersonelDto> listPersonel(Gorev gorev) {
        return personelDao.findAll(gorev);
    }

    public List<EkHizmetDto> listEkHizmetler() {
        return ekHizmetDao.findAll();
    }
}
