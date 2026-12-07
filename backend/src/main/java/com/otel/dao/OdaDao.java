package com.otel.dao;

import com.otel.dto.response.OdaDto;
import com.otel.entity.enums.OdaDurum;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class OdaDao {

    private static final String SQL_FIND_ALL = """
            SELECT o.id, o.oda_no, o.kat, o.oda_tipi_id, ot.tip_adi, o.durum
              FROM oda o
              JOIN oda_tipi ot ON ot.id = o.oda_tipi_id
             ORDER BY o.oda_no ASC
            """;

    private static final String SQL_FIND_BY_ID = """
            SELECT o.id, o.oda_no, o.kat, o.oda_tipi_id, ot.tip_adi, o.durum
              FROM oda o
              JOIN oda_tipi ot ON ot.id = o.oda_tipi_id
             WHERE o.id = ?
            """;

    private static final String SQL_INSERT = """
            INSERT INTO oda (oda_no, kat, oda_tipi_id, durum)
            VALUES (?, ?, ?, 'BOS')
            """;

    private static final String SQL_UPDATE = """
            UPDATE oda
               SET oda_no = ?, kat = ?, oda_tipi_id = ?
             WHERE id = ?
            """;

    private static final String SQL_UPDATE_DURUM = """
            UPDATE oda
               SET durum = ?
             WHERE id = ?
               AND durum IN ('BOS', 'BAKIMDA')
            """;

    private static final String SQL_DELETE = "DELETE FROM oda WHERE id = ?";

    private final JdbcTemplate jdbcTemplate;

    public OdaDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<OdaDto> findAll() {
        return jdbcTemplate.query(SQL_FIND_ALL, OdaDao::mapRow);
    }

    public Optional<OdaDto> findById(Integer id) {
        List<OdaDto> rows = jdbcTemplate.query(SQL_FIND_BY_ID, OdaDao::mapRow, id);
        return rows.stream().findFirst();
    }

    public Integer insert(String odaNo, Integer kat, Integer odaTipiId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, odaNo);
            ps.setInt(2, kat);
            ps.setInt(3, odaTipiId);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Oda kimliği üretilemedi").intValue();
    }

    public int update(Integer id, String odaNo, Integer kat, Integer odaTipiId) {
        return jdbcTemplate.update(SQL_UPDATE, odaNo, kat, odaTipiId, id);
    }

    public int updateDurumIfBosOrBakimda(Integer id, OdaDurum durum) {
        return jdbcTemplate.update(SQL_UPDATE_DURUM, durum.name(), id);
    }

    public int delete(Integer id) {
        return jdbcTemplate.update(SQL_DELETE, id);
    }

    private static OdaDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new OdaDto(
                rs.getInt("id"),
                rs.getString("oda_no"),
                rs.getInt("kat"),
                rs.getInt("oda_tipi_id"),
                rs.getString("tip_adi"),
                OdaDurum.valueOf(rs.getString("durum"))
        );
    }
}
