package com.otel.service;

import com.otel.dao.ProcedureDao;
import com.otel.dto.response.AylikRaporDto;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RaporService {

    private final ProcedureDao procedureDao;
    private final Clock clock;

    public RaporService(ProcedureDao procedureDao, Clock clock) {
        this.procedureDao = procedureDao;
        this.clock = clock;
    }

    public List<AylikRaporDto> getAylikRapor(Integer yil) {
        int targetYear = yil != null ? yil : LocalDate.now(clock).getYear();
        return procedureDao.aylikRapor(targetYear);
    }
}
