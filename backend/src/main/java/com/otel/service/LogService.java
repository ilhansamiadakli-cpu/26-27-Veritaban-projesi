package com.otel.service;

import com.otel.dao.LogDao;
import com.otel.dto.response.IslemLogDto;
import com.otel.exception.AlanHatasi;
import com.otel.exception.FieldValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LogService {

    private static final Set<String> ALLOWED_TABLES = Set.of("rezervasyon", "odeme");

    private final LogDao logDao;

    public LogService(LogDao logDao) {
        this.logDao = logDao;
    }

    public List<IslemLogDto> listLogs(String tablo, Integer limit) {
        List<AlanHatasi> errors = new ArrayList<>();
        String normalizedTablo = null;

        if (tablo != null && !tablo.isBlank()) {
            normalizedTablo = tablo.trim().toLowerCase(Locale.ROOT);
            if (!ALLOWED_TABLES.contains(normalizedTablo)) {
                errors.add(new AlanHatasi("tablo", "Tablo yalnızca 'rezervasyon' veya 'odeme' olabilir."));
            }
        }

        int effectiveLimit = limit != null ? limit : 100;
        if (effectiveLimit < 1 || effectiveLimit > 500) {
            errors.add(new AlanHatasi("limit", "Limit 1 ile 500 arasında olmalıdır."));
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        return logDao.findLogs(normalizedTablo, effectiveLimit);
    }
}
