package com.otel.dao;

import com.otel.entity.enums.OdaDurum;
import com.otel.entity.enums.TemizlikDurum;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class TemizlikDao {

    private static final String SQL_FIND_ODA_DURUM = "SELECT durum FROM oda WHERE id = ?";

    private static final String SQL_INSERT_TEMIZLIK = """
            INSERT INTO temizlik_kaydi (oda_id, personel_id, durum)
            VALUES (?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;

    public TemizlikDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<OdaDurum> findOdaDurumByOdaId(Integer odaId) {
        List<OdaDurum> rows = jdbcTemplate.query(
                SQL_FIND_ODA_DURUM,
                (rs, rowNum) -> OdaDurum.valueOf(rs.getString("durum")),
                odaId
        );
        return rows.stream().findFirst();
    }

    public Integer insertTemizlikKaydi(Integer odaId, Integer personelId, TemizlikDurum durum) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    SQL_INSERT_TEMIZLIK, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, odaId);
            ps.setInt(2, personelId);
            ps.setString(3, durum.name());
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Temizlik kaydı kimliği üretilemedi").intValue();
    }
}
