package com.otel.exception;

import java.sql.SQLException;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class SqlErrorTranslator {

    public Optional<TranslatedError> translate(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql) {
                int errno = sql.getErrorCode();
                String msg = sql.getMessage() == null ? "" : sql.getMessage();
                String detay = msg.contains(": ") ? msg.substring(msg.indexOf(": ") + 2) : msg;
                if ("45000".equals(sql.getSQLState())) {
                    return ErrorCode.fromErrno(errno)
                            .map(code -> new TranslatedError(code, detay, errno, true));
                }
                return switch (errno) {
                    case 1062 -> Optional.of(new TranslatedError(ErrorCode.ERR_TEKRAR_KAYIT, null, errno, false));
                    case 1451 -> Optional.of(new TranslatedError(ErrorCode.ERR_KAYIT_KULLANIMDA, null, errno, false));
                    case 1452 -> Optional.of(new TranslatedError(ErrorCode.ERR_GECERSIZ_REFERANS, null, errno, false));
                    case 3819 -> Optional.of(new TranslatedError(ErrorCode.ERR_KISIT_IHLALI, null, errno, false));
                    case 1406 -> Optional.of(new TranslatedError(ErrorCode.ERR_DEGER_COK_UZUN, null, errno, false));
                    default -> Optional.empty();
                };
            }
        }
        return Optional.empty();
    }
}
