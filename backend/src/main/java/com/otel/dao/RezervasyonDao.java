package com.otel.dao;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class RezervasyonDao {

    private static final String SQL_INSERT_REZERVASYON = """
            INSERT INTO rezervasyon (misafir_id, oda_id, giris_tarihi, cikis_tarihi, kisi_sayisi, durum)
            VALUES (?, ?, ?, ?, ?, 'BEKLEMEDE')
            """;

    private static final String SQL_UPDATE_DURUM_IPTAL = """
            UPDATE rezervasyon
               SET durum = 'IPTAL'
             WHERE id = ?
            """;

    private static final String SQL_UPDATE_DURUM_ONAYLI = """
            UPDATE rezervasyon
               SET durum = 'ONAYLI'
             WHERE id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public RezervasyonDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Integer insertRezervasyon(
            Integer misafirId,
            Integer odaId,
            LocalDate girisTarihi,
            LocalDate cikisTarihi,
            Integer kisiSayisi) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    SQL_INSERT_REZERVASYON, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, misafirId);
            ps.setInt(2, odaId);
            ps.setDate(3, Date.valueOf(girisTarihi));
            ps.setDate(4, Date.valueOf(cikisTarihi));
            ps.setInt(5, kisiSayisi);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Rezervasyon kimliği üretilemedi").intValue();
    }

    public int cancelRezervasyon(Integer rezervasyonId) {
        return jdbcTemplate.update(SQL_UPDATE_DURUM_IPTAL, rezervasyonId);
    }

    public int approveRezervasyon(Integer rezervasyonId) {
        return jdbcTemplate.update(SQL_UPDATE_DURUM_ONAYLI, rezervasyonId);
    }
}
