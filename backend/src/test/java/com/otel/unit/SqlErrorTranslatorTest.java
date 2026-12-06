package com.otel.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.otel.exception.ErrorCode;
import com.otel.exception.SqlErrorTranslator;
import com.otel.exception.TranslatedError;
import java.sql.SQLException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

class SqlErrorTranslatorTest {

    private final SqlErrorTranslator translator = new SqlErrorTranslator();

    @ParameterizedTest
    @CsvSource({
            "50001, ERR_CAKISMA, 409",
            "50002, ERR_GECERSIZ_TARIH, 400",
            "50003, ERR_KAPASITE_ASIMI, 400",
            "50004, ERR_ODA_BULUNAMADI, 404",
            "50005, ERR_ODA_BAKIMDA, 409",
            "50006, ERR_SURE_ASIMI, 400",
            "50007, ERR_GECERSIZ_YIL, 400",
            "50008, ERR_IPTAL_GERI_ALINAMAZ, 409",
            "50010, ERR_SEZON_CAKISMA, 409",
            "50020, ERR_KONAKLAMA_KAPALI, 409",
            "50030, ERR_REZERVASYON_BULUNAMADI, 404",
            "50031, ERR_REZERVASYON_ONAYSIZ, 409",
            "50032, ERR_CHECKIN_TARIHI, 409",
            "50033, ERR_ZATEN_CHECKIN, 409",
            "50034, ERR_ODA_HAZIR_DEGIL, 409",
            "50040, ERR_KONAKLAMA_BULUNAMADI, 404",
            "50041, ERR_ZATEN_CHECKOUT, 409",
            "50042, ERR_ODEME_TUTARI, 409"
    })
    void translatesAllBusinessRuleErrnos(int errno, ErrorCode expectedCode, int expectedHttpStatus) {
        SQLException sqlEx = new SQLException(expectedCode.name() + ": test detay", "45000", errno);

        Optional<TranslatedError> result = translator.translate(sqlEx);

        assertThat(result).isPresent();
        assertThat(result.get().errorCode()).isEqualTo(expectedCode);
        assertThat(result.get().errorCode().getHttpStatus().value()).isEqualTo(expectedHttpStatus);
        assertThat(result.get().detay()).isEqualTo("test detay");
        assertThat(result.get().businessRule()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "1062, ERR_TEKRAR_KAYIT, 409",
            "1451, ERR_KAYIT_KULLANIMDA, 409",
            "1452, ERR_GECERSIZ_REFERANS, 400",
            "3819, ERR_KISIT_IHLALI, 400",
            "1406, ERR_DEGER_COK_UZUN, 400"
    })
    void translatesMysqlConstraintErrnos(int errno, ErrorCode expectedCode, int expectedHttpStatus) {
        SQLException sqlEx = new SQLException("constraint error", "23000", errno);

        Optional<TranslatedError> result = translator.translate(sqlEx);

        assertThat(result).isPresent();
        assertThat(result.get().errorCode()).isEqualTo(expectedCode);
        assertThat(result.get().errorCode().getHttpStatus().value()).isEqualTo(expectedHttpStatus);
        assertThat(result.get().detay()).isNull();
        assertThat(result.get().businessRule()).isFalse();
    }

    @Test
    void returnsEmptyForUnknown45000Errno() {
        SQLException sqlEx = new SQLException("ERR_UNKNOWN: unknown", "45000", 59999);

        assertThat(translator.translate(sqlEx)).isEmpty();
    }

    @Test
    void translatesDeeplyWrappedSqlException() {
        SQLException root = new SQLException(
                "ERR_CAKISMA: oda bu tarihlerde dolu (cakisan rezervasyon #8)", "45000", 50001);
        RuntimeException wrapped = new DataIntegrityViolationException(
                "insert failed", new RuntimeException("layer", root));

        Optional<TranslatedError> result = translator.translate(wrapped);

        assertThat(result).isPresent();
        assertThat(result.get().errorCode()).isEqualTo(ErrorCode.ERR_CAKISMA);
        assertThat(result.get().detay()).isEqualTo("oda bu tarihlerde dolu (cakisan rezervasyon #8)");
    }

    @Test
    void returnsEmptyForNonSqlException() {
        assertThat(translator.translate(new IllegalStateException("unrelated"))).isEmpty();
    }
}
