package com.otel.dao;

import com.otel.dto.response.EkHizmetDto;
import java.math.BigDecimal;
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
public class EkHizmetDao {

    private static final String SQL_FIND_ALL = """
            SELECT id, hizmet_adi, birim_fiyat
              FROM ek_hizmet
             ORDER BY id ASC
            """;

    private static final String SQL_FIND_BY_ID = """
            SELECT id, hizmet_adi, birim_fiyat
              FROM ek_hizmet
             WHERE id = ?
            """;

    private static final String SQL_INSERT = """
            INSERT INTO ek_hizmet (hizmet_adi, birim_fiyat)
            VALUES (?, ?)
            """;

    private static final String SQL_UPDATE = """
            UPDATE ek_hizmet
               SET hizmet_adi = ?, birim_fiyat = ?
             WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM ek_hizmet WHERE id = ?";

    private final JdbcTemplate jdbcTemplate;

    public EkHizmetDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<EkHizmetDto> findAll() {
        return jdbcTemplate.query(SQL_FIND_ALL, EkHizmetDao::mapRow);
    }

    public Optional<EkHizmetDto> findById(Integer id) {
        List<EkHizmetDto> rows = jdbcTemplate.query(SQL_FIND_BY_ID, EkHizmetDao::mapRow, id);
        return rows.stream().findFirst();
    }

    public Integer insert(String hizmetAdi, BigDecimal birimFiyat) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, hizmetAdi);
            ps.setBigDecimal(2, birimFiyat);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Ek hizmet kimliği üretilemedi").intValue();
    }

    public int update(Integer id, String hizmetAdi, BigDecimal birimFiyat) {
        return jdbcTemplate.update(SQL_UPDATE, hizmetAdi, birimFiyat, id);
    }

    public int delete(Integer id) {
        return jdbcTemplate.update(SQL_DELETE, id);
    }

    private static EkHizmetDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new EkHizmetDto(
                rs.getInt("id"),
                rs.getString("hizmet_adi"),
                rs.getBigDecimal("birim_fiyat")
        );
    }
}
