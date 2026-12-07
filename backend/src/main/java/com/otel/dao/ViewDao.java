package com.otel.dao;

import com.otel.dto.response.GecmisKonaklamaDto;
import com.otel.dto.response.RezervasyonDto;
import com.otel.entity.enums.RezervasyonDurum;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ViewDao {

    private static final String SQL_REZ_BY_ID =
            "SELECT * FROM v_rezervasyon_detay WHERE rezervasyon_id = ?";

    private static final String SQL_REZ_BY_MISAFIR =
            "SELECT * FROM v_rezervasyon_detay WHERE misafir_id = ? ORDER BY olusturma_zamani DESC, rezervasyon_id DESC";

    private static final String SQL_MISAFIR_GECMIS =
            "SELECT * FROM v_misafir_gecmis WHERE misafir_id = ? ORDER BY cikis_zamani DESC, konaklama_id DESC";

    private final JdbcTemplate jdbcTemplate;

    public ViewDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<RezervasyonDto> findRezervasyonDetayById(Integer rezervasyonId) {
        List<RezervasyonDto> rows = jdbcTemplate.query(
                SQL_REZ_BY_ID,
                ViewDao::mapRezervasyon,
                rezervasyonId
        );
        return rows.stream().findFirst();
    }

    public List<RezervasyonDto> findRezervasyonDetayByMisafirId(Integer misafirId) {
        return jdbcTemplate.query(
                SQL_REZ_BY_MISAFIR,
                ViewDao::mapRezervasyon,
                misafirId
        );
    }

    public List<GecmisKonaklamaDto> findMisafirGecmisByMisafirId(Integer misafirId) {
        return jdbcTemplate.query(
                SQL_MISAFIR_GECMIS,
                (rs, rowNum) -> new GecmisKonaklamaDto(
                        rs.getInt("konaklama_id"),
                        rs.getInt("rezervasyon_id"),
                        rs.getString("oda_no"),
                        rs.getString("tip_adi"),
                        rs.getDate("giris_tarihi").toLocalDate(),
                        rs.getDate("cikis_tarihi").toLocalDate(),
                        rs.getTimestamp("giris_zamani").toLocalDateTime(),
                        rs.getTimestamp("cikis_zamani").toLocalDateTime(),
                        rs.getBigDecimal("oda_tutari"),
                        rs.getBigDecimal("hizmet_tutari"),
                        rs.getBigDecimal("odenen_tutar")
                ),
                misafirId
        );
    }

    private static RezervasyonDto mapRezervasyon(ResultSet rs, int rowNum) throws SQLException {
        return new RezervasyonDto(
                rs.getInt("rezervasyon_id"),
                rs.getInt("misafir_id"),
                rs.getString("misafir_ad_soyad"),
                rs.getString("misafir_eposta"),
                rs.getInt("oda_id"),
                rs.getString("oda_no"),
                rs.getString("tip_adi"),
                rs.getDate("giris_tarihi").toLocalDate(),
                rs.getDate("cikis_tarihi").toLocalDate(),
                rs.getInt("gece_sayisi"),
                rs.getInt("kisi_sayisi"),
                RezervasyonDurum.valueOf(rs.getString("durum")),
                rs.getTimestamp("olusturma_zamani").toLocalDateTime(),
                rs.getBigDecimal("oda_tutari"),
                rs.getObject("konaklama_id", Integer.class)
        );
    }
}
