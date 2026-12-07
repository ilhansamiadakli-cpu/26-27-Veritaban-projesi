package com.otel.dao;

import com.otel.dto.response.MusaitOdaDto;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProcedureDao {

    private static final String SQL_SP_BOS_ODALAR = "CALL sp_bos_odalar(?, ?, ?, ?)";
    private static final String SQL_FN_ODA_UCRETI = "SELECT fn_oda_ucreti(?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    public ProcedureDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<MusaitOdaDto> bosOdalar(LocalDate giris, LocalDate cikis, Integer odaTipiId, Integer kisi) {
        Object[] args = new Object[]{
                giris != null ? Date.valueOf(giris) : null,
                cikis != null ? Date.valueOf(cikis) : null,
                odaTipiId,
                kisi
        };
        int[] argTypes = new int[]{Types.DATE, Types.DATE, Types.INTEGER, Types.INTEGER};

        return jdbcTemplate.query(
                SQL_SP_BOS_ODALAR,
                args,
                argTypes,
                (rs, rowNum) -> new MusaitOdaDto(
                        rs.getInt("oda_id"),
                        rs.getString("oda_no"),
                        rs.getInt("kat"),
                        rs.getInt("oda_tipi_id"),
                        rs.getString("tip_adi"),
                        rs.getInt("kapasite"),
                        rs.getInt("gece_sayisi"),
                        rs.getBigDecimal("toplam_tutar")
                )
        );
    }

    public BigDecimal odaUcreti(Integer odaTipiId, LocalDate giris, LocalDate cikis) {
        return jdbcTemplate.queryForObject(
                SQL_FN_ODA_UCRETI,
                BigDecimal.class,
                odaTipiId,
                giris != null ? Date.valueOf(giris) : null,
                cikis != null ? Date.valueOf(cikis) : null
        );
    }
}
