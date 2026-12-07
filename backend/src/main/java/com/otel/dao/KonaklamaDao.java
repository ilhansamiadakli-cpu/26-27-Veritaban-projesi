package com.otel.dao;

import com.otel.dto.response.KonaklamaHizmetDto;
import com.otel.entity.enums.OdaDurum;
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
public class KonaklamaDao {

    private static final String SQL_EXISTS = "SELECT COUNT(*) FROM konaklama WHERE id = ?";

    private static final String SQL_FIND_ODA_NO = """
            SELECT o.oda_no
              FROM konaklama k
              JOIN rezervasyon r ON r.id = k.rezervasyon_id
              JOIN oda o ON o.id = r.oda_id
             WHERE k.id = ?
            """;

    private static final String SQL_FIND_ODA_DURUM = """
            SELECT o.durum
              FROM konaklama k
              JOIN rezervasyon r ON r.id = k.rezervasyon_id
              JOIN oda o ON o.id = r.oda_id
             WHERE k.id = ?
            """;

    private static final String SQL_FIND_HIZMETLER = """
            SELECT kh.id,
                   kh.konaklama_id,
                   kh.ek_hizmet_id,
                   eh.hizmet_adi,
                   kh.adet,
                   kh.birim_fiyat,
                   (kh.adet * kh.birim_fiyat) AS tutar,
                   kh.tarih
              FROM konaklama_hizmeti kh
              JOIN ek_hizmet eh ON eh.id = kh.ek_hizmet_id
             WHERE kh.konaklama_id = ?
             ORDER BY kh.tarih ASC, kh.id ASC
            """;

    private static final String SQL_FIND_HIZMET_BY_ID = """
            SELECT kh.id,
                   kh.konaklama_id,
                   kh.ek_hizmet_id,
                   eh.hizmet_adi,
                   kh.adet,
                   kh.birim_fiyat,
                   (kh.adet * kh.birim_fiyat) AS tutar,
                   kh.tarih
              FROM konaklama_hizmeti kh
              JOIN ek_hizmet eh ON eh.id = kh.ek_hizmet_id
             WHERE kh.id = ?
            """;

    private static final String SQL_INSERT_HIZMET = """
            INSERT INTO konaklama_hizmeti (konaklama_id, ek_hizmet_id, adet, birim_fiyat)
            VALUES (?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;

    public KonaklamaDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean existsById(Integer konaklamaId) {
        Integer count = jdbcTemplate.queryForObject(SQL_EXISTS, Integer.class, konaklamaId);
        return count != null && count > 0;
    }

    public Optional<String> findOdaNoByKonaklamaId(Integer konaklamaId) {
        List<String> rows = jdbcTemplate.query(
                SQL_FIND_ODA_NO,
                (rs, rowNum) -> rs.getString("oda_no"),
                konaklamaId
        );
        return rows.stream().findFirst();
    }

    public Optional<OdaDurum> findOdaDurumByKonaklamaId(Integer konaklamaId) {
        List<OdaDurum> rows = jdbcTemplate.query(
                SQL_FIND_ODA_DURUM,
                (rs, rowNum) -> OdaDurum.valueOf(rs.getString("durum")),
                konaklamaId
        );
        return rows.stream().findFirst();
    }

    public List<KonaklamaHizmetDto> findHizmetlerByKonaklamaId(Integer konaklamaId) {
        return jdbcTemplate.query(SQL_FIND_HIZMETLER, KonaklamaDao::mapHizmet, konaklamaId);
    }

    public Optional<KonaklamaHizmetDto> findHizmetById(Integer id) {
        List<KonaklamaHizmetDto> rows = jdbcTemplate.query(SQL_FIND_HIZMET_BY_ID, KonaklamaDao::mapHizmet, id);
        return rows.stream().findFirst();
    }

    public Integer insertKonaklamaHizmeti(
            Integer konaklamaId, Integer ekHizmetId, Integer adet, BigDecimal birimFiyat) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    SQL_INSERT_HIZMET, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, konaklamaId);
            ps.setInt(2, ekHizmetId);
            ps.setInt(3, adet);
            ps.setBigDecimal(4, birimFiyat);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Konaklama hizmeti kimliği üretilemedi").intValue();
    }

    private static KonaklamaHizmetDto mapHizmet(ResultSet rs, int rowNum) throws SQLException {
        return new KonaklamaHizmetDto(
                rs.getInt("id"),
                rs.getInt("konaklama_id"),
                rs.getInt("ek_hizmet_id"),
                rs.getString("hizmet_adi"),
                rs.getInt("adet"),
                rs.getBigDecimal("birim_fiyat"),
                rs.getBigDecimal("tutar"),
                rs.getTimestamp("tarih").toLocalDateTime()
        );
    }
}
