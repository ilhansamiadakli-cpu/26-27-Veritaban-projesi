package com.otel.dao;

import com.otel.dto.response.OdaTipiDto;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OdaTipiDao {

    private static final String SQL_FIND_ALL_ODA_TIPLERI = """
            SELECT id, tip_adi, kapasite, aciklama, temel_fiyat
              FROM oda_tipi
             ORDER BY id
            """;

    private static final String SQL_FIND_ODA_TIPI_ID_BY_ODA_ID = """
            SELECT oda_tipi_id
              FROM oda
             WHERE id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public OdaTipiDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<OdaTipiDto> findAllOdaTipleri() {
        return jdbcTemplate.query(
                SQL_FIND_ALL_ODA_TIPLERI,
                (rs, rowNum) -> new OdaTipiDto(
                        rs.getInt("id"),
                        rs.getString("tip_adi"),
                        rs.getInt("kapasite"),
                        rs.getString("aciklama"),
                        rs.getBigDecimal("temel_fiyat")
                )
        );
    }

    public Optional<Integer> findOdaTipiIdByOdaId(Integer odaId) {
        List<Integer> rows = jdbcTemplate.query(
                SQL_FIND_ODA_TIPI_ID_BY_ODA_ID,
                (rs, rowNum) -> rs.getInt("oda_tipi_id"),
                odaId
        );
        return rows.stream().findFirst();
    }
}
