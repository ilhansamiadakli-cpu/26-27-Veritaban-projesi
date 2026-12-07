package com.otel.dao;

import com.otel.dto.response.EkHizmetDto;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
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

    private final JdbcTemplate jdbcTemplate;

    public EkHizmetDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<EkHizmetDto> findAll() {
        return jdbcTemplate.query(
                SQL_FIND_ALL,
                (rs, rowNum) -> new EkHizmetDto(
                        rs.getInt("id"),
                        rs.getString("hizmet_adi"),
                        rs.getBigDecimal("birim_fiyat")
                )
        );
    }

    public Optional<EkHizmetDto> findById(Integer id) {
        List<EkHizmetDto> rows = jdbcTemplate.query(
                SQL_FIND_BY_ID,
                (rs, rowNum) -> new EkHizmetDto(
                        rs.getInt("id"),
                        rs.getString("hizmet_adi"),
                        rs.getBigDecimal("birim_fiyat")
                ),
                id
        );
        return rows.stream().findFirst();
    }
}
