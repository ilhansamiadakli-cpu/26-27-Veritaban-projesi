package com.otel.dao;

import com.otel.dto.response.BugunHareketDto;
import com.otel.dto.response.GecmisKonaklamaDto;
import com.otel.dto.response.OdaDurumDto;
import com.otel.dto.response.RezervasyonDto;
import com.otel.entity.enums.OdaDurum;
import com.otel.entity.enums.RezervasyonDurum;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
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

    private static final String SQL_REZ_FILTERED = """
            SELECT * FROM v_rezervasyon_detay
             WHERE (? IS NULL OR durum = ?)
               AND (? IS NULL OR (giris_tarihi <= ? AND ? < cikis_tarihi))
             ORDER BY giris_tarihi ASC, rezervasyon_id ASC
            """;

    private static final String SQL_MISAFIR_GECMIS =
            "SELECT * FROM v_misafir_gecmis WHERE misafir_id = ? ORDER BY cikis_zamani DESC, konaklama_id DESC";

    private static final String SQL_BUGUN_GIRIS_CIKIS =
            "SELECT * FROM v_bugun_giris_cikis";

    private static final String SQL_ODA_DURUM =
            "SELECT * FROM v_oda_durum ORDER BY oda_no ASC";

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

    public List<RezervasyonDto> findRezervasyonDetayFiltered(RezervasyonDurum durum, LocalDate tarih) {
        String durumStr = durum != null ? durum.name() : null;
        Date sqlTarih = tarih != null ? Date.valueOf(tarih) : null;
        Object[] args = new Object[]{durumStr, durumStr, sqlTarih, sqlTarih, sqlTarih};
        int[] argTypes = new int[]{Types.VARCHAR, Types.VARCHAR, Types.DATE, Types.DATE, Types.DATE};
        return jdbcTemplate.query(SQL_REZ_FILTERED, args, argTypes, ViewDao::mapRezervasyon);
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

    public List<BugunHareketDto> findBugunGirisCikis() {
        return jdbcTemplate.query(
                SQL_BUGUN_GIRIS_CIKIS,
                (rs, rowNum) -> new BugunHareketDto(
                        rs.getString("hareket"),
                        rs.getInt("rezervasyon_id"),
                        rs.getObject("konaklama_id", Integer.class),
                        rs.getInt("misafir_id"),
                        rs.getString("misafir_ad_soyad"),
                        rs.getString("telefon"),
                        rs.getInt("oda_id"),
                        rs.getString("oda_no"),
                        rs.getDate("giris_tarihi").toLocalDate(),
                        rs.getDate("cikis_tarihi").toLocalDate(),
                        rs.getInt("kisi_sayisi"),
                        RezervasyonDurum.valueOf(rs.getString("rezervasyon_durumu")),
                        rs.getString("islem_durumu")
                )
        );
    }

    public List<OdaDurumDto> findOdaDurumlari() {
        return jdbcTemplate.query(
                SQL_ODA_DURUM,
                (rs, rowNum) -> {
                    Timestamp sonTemizlik = rs.getTimestamp("son_temizlik_tarihi");
                    Date planlananCikis = rs.getDate("planlanan_cikis");
                    return new OdaDurumDto(
                            rs.getInt("oda_id"),
                            rs.getString("oda_no"),
                            rs.getInt("kat"),
                            rs.getString("tip_adi"),
                            OdaDurum.valueOf(rs.getString("durum")),
                            sonTemizlik != null ? sonTemizlik.toLocalDateTime() : null,
                            rs.getObject("aktif_konaklama_id", Integer.class),
                            rs.getString("aktif_misafir"),
                            planlananCikis != null ? planlananCikis.toLocalDate() : null
                    );
                }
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
