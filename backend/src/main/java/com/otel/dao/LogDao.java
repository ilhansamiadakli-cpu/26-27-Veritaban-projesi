package com.otel.dao;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.otel.dto.response.IslemLogDto;
import java.sql.Types;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LogDao {

    private static final String SQL_FIND_LOGS = """
            SELECT id, tablo_adi, islem, kayit_id, eski_deger, yeni_deger, db_kullanici, islem_zamani
              FROM islem_log
             WHERE (? IS NULL OR tablo_adi = ?)
             ORDER BY id DESC
             LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public LogDao(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public List<IslemLogDto> findLogs(String tablo, int limit) {
        return jdbcTemplate.query(
                SQL_FIND_LOGS,
                new Object[]{tablo, tablo, limit},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.INTEGER},
                (rs, rowNum) -> new IslemLogDto(
                        rs.getLong("id"),
                        rs.getString("tablo_adi"),
                        rs.getString("islem"),
                        rs.getInt("kayit_id"),
                        parseJson(rs.getString("eski_deger")),
                        parseJson(rs.getString("yeni_deger")),
                        rs.getString("db_kullanici"),
                        rs.getTimestamp("islem_zamani").toLocalDateTime()
                )
        );
    }

    private JsonNode parseJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("islem_log JSON değeri ayrıştırılamadı", ex);
        }
    }
}
