package com.otel.dao;

import com.otel.dto.response.OdaTipiDto;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class OdaTipiDao {

    private static final String SQL_FIND_ALL_ODA_TIPLERI = """
            SELECT id, tip_adi, kapasite, aciklama, temel_fiyat
              FROM oda_tipi
             ORDER BY id ASC
            """;

    private static final String SQL_FIND_BY_ID = """
            SELECT id, tip_adi, kapasite, aciklama, temel_fiyat
              FROM oda_tipi
             WHERE id = ?
            """;

    private static final String SQL_FIND_ODA_TIPI_ID_BY_ODA_ID = """
            SELECT oda_tipi_id
              FROM oda
             WHERE id = ?
            """;

    private static final String SQL_INSERT = """
            INSERT INTO oda_tipi (tip_adi, kapasite, aciklama, temel_fiyat)
            VALUES (?, ?, ?, ?)
            """;

    private static final String SQL_UPDATE = """
            UPDATE oda_tipi
               SET tip_adi = ?, kapasite = ?, aciklama = ?, temel_fiyat = ?
             WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM oda_tipi WHERE id = ?";

    private final JdbcTemplate jdbcTemplate;

    public OdaTipiDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<OdaTipiDto> findAllOdaTipleri() {
        return jdbcTemplate.query(SQL_FIND_ALL_ODA_TIPLERI, OdaTipiDao::mapRow);
    }

    public Optional<OdaTipiDto> findById(Integer id) {
        List<OdaTipiDto> rows = jdbcTemplate.query(SQL_FIND_BY_ID, OdaTipiDao::mapRow, id);
        return rows.stream().findFirst();
    }

    public Optional<Integer> findOdaTipiIdByOdaId(Integer odaId) {
        List<Integer> rows = jdbcTemplate.query(
                SQL_FIND_ODA_TIPI_ID_BY_ODA_ID,
                (rs, rowNum) -> rs.getInt("oda_tipi_id"),
                odaId
        );
        return rows.stream().findFirst();
    }

    public Integer insert(String tipAdi, Integer kapasite, String aciklama, BigDecimal temelFiyat) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, tipAdi);
            ps.setInt(2, kapasite);
            if (aciklama != null) {
                ps.setString(3, aciklama);
            } else {
                ps.setNull(3, Types.VARCHAR);
            }
            ps.setBigDecimal(4, temelFiyat);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Oda tipi kimliği üretilemedi").intValue();
    }

    public int update(Integer id, String tipAdi, Integer kapasite, String aciklama, BigDecimal temelFiyat) {
        return jdbcTemplate.update(SQL_UPDATE, tipAdi, kapasite, aciklama, temelFiyat, id);
    }

    public int delete(Integer id) {
        return jdbcTemplate.update(SQL_DELETE, id);
    }

    private static OdaTipiDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new OdaTipiDto(
                rs.getInt("id"),
                rs.getString("tip_adi"),
                rs.getInt("kapasite"),
                rs.getString("aciklama"),
                rs.getBigDecimal("temel_fiyat")
        );
    }
}
