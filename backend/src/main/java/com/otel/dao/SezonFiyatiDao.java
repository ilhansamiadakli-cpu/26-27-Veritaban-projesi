package com.otel.dao;

import com.otel.dto.response.SezonFiyatiDto;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class SezonFiyatiDao {

    private static final String SQL_FIND_ALL = """
            SELECT sf.id, sf.oda_tipi_id, ot.tip_adi, sf.sezon_adi,
                   sf.baslangic_tarihi, sf.bitis_tarihi, sf.gecelik_fiyat
              FROM sezon_fiyati sf
              JOIN oda_tipi ot ON ot.id = sf.oda_tipi_id
             ORDER BY sf.oda_tipi_id ASC, sf.baslangic_tarihi ASC, sf.id ASC
            """;

    private static final String SQL_FIND_BY_ID = """
            SELECT sf.id, sf.oda_tipi_id, ot.tip_adi, sf.sezon_adi,
                   sf.baslangic_tarihi, sf.bitis_tarihi, sf.gecelik_fiyat
              FROM sezon_fiyati sf
              JOIN oda_tipi ot ON ot.id = sf.oda_tipi_id
             WHERE sf.id = ?
            """;

    private static final String SQL_INSERT = """
            INSERT INTO sezon_fiyati (oda_tipi_id, sezon_adi, baslangic_tarihi, bitis_tarihi, gecelik_fiyat)
            VALUES (?, ?, ?, ?, ?)
            """;

    private static final String SQL_UPDATE = """
            UPDATE sezon_fiyati
               SET oda_tipi_id = ?, sezon_adi = ?, baslangic_tarihi = ?, bitis_tarihi = ?, gecelik_fiyat = ?
             WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM sezon_fiyati WHERE id = ?";

    private final JdbcTemplate jdbcTemplate;

    public SezonFiyatiDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SezonFiyatiDto> findAll() {
        return jdbcTemplate.query(SQL_FIND_ALL, SezonFiyatiDao::mapRow);
    }

    public Optional<SezonFiyatiDto> findById(Integer id) {
        List<SezonFiyatiDto> rows = jdbcTemplate.query(SQL_FIND_BY_ID, SezonFiyatiDao::mapRow, id);
        return rows.stream().findFirst();
    }

    public Integer insert(
            Integer odaTipiId,
            String sezonAdi,
            LocalDate baslangicTarihi,
            LocalDate bitisTarihi,
            BigDecimal gecelikFiyat) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, odaTipiId);
            ps.setString(2, sezonAdi);
            ps.setDate(3, Date.valueOf(baslangicTarihi));
            ps.setDate(4, Date.valueOf(bitisTarihi));
            ps.setBigDecimal(5, gecelikFiyat);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Sezon fiyatı kimliği üretilemedi").intValue();
    }

    public int update(
            Integer id,
            Integer odaTipiId,
            String sezonAdi,
            LocalDate baslangicTarihi,
            LocalDate bitisTarihi,
            BigDecimal gecelikFiyat) {
        return jdbcTemplate.update(
                SQL_UPDATE,
                odaTipiId,
                sezonAdi,
                Date.valueOf(baslangicTarihi),
                Date.valueOf(bitisTarihi),
                gecelikFiyat,
                id
        );
    }

    public int delete(Integer id) {
        return jdbcTemplate.update(SQL_DELETE, id);
    }

    private static SezonFiyatiDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new SezonFiyatiDto(
                rs.getInt("id"),
                rs.getInt("oda_tipi_id"),
                rs.getString("tip_adi"),
                rs.getString("sezon_adi"),
                rs.getDate("baslangic_tarihi").toLocalDate(),
                rs.getDate("bitis_tarihi").toLocalDate(),
                rs.getBigDecimal("gecelik_fiyat")
        );
    }
}
