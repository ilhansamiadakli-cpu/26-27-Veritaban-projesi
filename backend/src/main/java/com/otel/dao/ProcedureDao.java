package com.otel.dao;

import com.otel.dto.response.AylikRaporDto;
import com.otel.dto.response.HesapDto;
import com.otel.dto.response.MusaitOdaDto;
import com.otel.entity.enums.OdemeTuru;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;

@Repository
public class ProcedureDao {

    private static final String SQL_SP_BOS_ODALAR = "CALL sp_bos_odalar(?, ?, ?, ?)";
    private static final String SQL_SP_AYLIK_RAPOR = "CALL sp_aylik_rapor(?)";
    private static final String SQL_FN_ODA_UCRETI = "SELECT fn_oda_ucreti(?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcCall spCheckin;
    private final SimpleJdbcCall spKonaklamaTutar;
    private final SimpleJdbcCall spCheckout;

    public ProcedureDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.spCheckin = new SimpleJdbcCall(jdbcTemplate)
                .withProcedureName("sp_checkin")
                .withoutProcedureColumnMetaDataAccess()
                .declareParameters(
                        new SqlParameter("p_rezervasyon_id", Types.INTEGER),
                        new SqlParameter("p_personel_id", Types.INTEGER),
                        new SqlOutParameter("p_konaklama_id", Types.INTEGER)
                );
        this.spKonaklamaTutar = new SimpleJdbcCall(jdbcTemplate)
                .withProcedureName("sp_konaklama_tutar")
                .withoutProcedureColumnMetaDataAccess()
                .declareParameters(
                        new SqlParameter("p_konaklama_id", Types.INTEGER),
                        new SqlOutParameter("p_oda_tutari", Types.DECIMAL),
                        new SqlOutParameter("p_hizmet_tutari", Types.DECIMAL),
                        new SqlOutParameter("p_toplam", Types.DECIMAL),
                        new SqlOutParameter("p_odenen", Types.DECIMAL)
                );
        this.spCheckout = new SimpleJdbcCall(jdbcTemplate)
                .withProcedureName("sp_checkout")
                .withoutProcedureColumnMetaDataAccess()
                .declareParameters(
                        new SqlParameter("p_konaklama_id", Types.INTEGER),
                        new SqlParameter("p_personel_id", Types.INTEGER),
                        new SqlParameter("p_tutar", Types.DECIMAL),
                        new SqlParameter("p_odeme_turu", Types.VARCHAR),
                        new SqlOutParameter("p_odeme_id", Types.INTEGER)
                );
    }

    public List<MusaitOdaDto> bosOdalar(LocalDate giris, LocalDate cikis, Integer odaTipiId, Integer kisi) {
        Object[] args = new Object[]{
                giris != null ? Date.valueOf(giris) : null,
                cikis != null ? Date.valueOf(cikis) : null,
                odaTipiId,
                kisi
        };
        int[] argTypes = new int[]{Types.DATE, Types.DATE, Types.INTEGER, Types.INTEGER};

        return jdbcTemplate.query(
                SQL_SP_BOS_ODALAR,
                args,
                argTypes,
                (rs, rowNum) -> new MusaitOdaDto(
                        rs.getInt("oda_id"),
                        rs.getString("oda_no"),
                        rs.getInt("kat"),
                        rs.getInt("oda_tipi_id"),
                        rs.getString("tip_adi"),
                        rs.getInt("kapasite"),
                        rs.getInt("gece_sayisi"),
                        rs.getBigDecimal("toplam_tutar")
                )
        );
    }

    public BigDecimal odaUcreti(Integer odaTipiId, LocalDate giris, LocalDate cikis) {
        return jdbcTemplate.queryForObject(
                SQL_FN_ODA_UCRETI,
                BigDecimal.class,
                odaTipiId,
                giris != null ? Date.valueOf(giris) : null,
                cikis != null ? Date.valueOf(cikis) : null
        );
    }

    public Integer checkin(Integer rezervasyonId, Integer personelId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("p_rezervasyon_id", rezervasyonId, Types.INTEGER)
                .addValue("p_personel_id", personelId, Types.INTEGER);
        Map<String, Object> out = spCheckin.execute(params);
        return toInt(out.get("p_konaklama_id"));
    }

    public HesapDto konaklamaTutar(Integer konaklamaId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("p_konaklama_id", konaklamaId, Types.INTEGER);
        Map<String, Object> out = spKonaklamaTutar.execute(params);
        BigDecimal odaTutari = toBigDecimal(out.get("p_oda_tutari"));
        BigDecimal hizmetTutari = toBigDecimal(out.get("p_hizmet_tutari"));
        BigDecimal toplam = toBigDecimal(out.get("p_toplam"));
        BigDecimal odenen = toBigDecimal(out.get("p_odenen"));
        BigDecimal kalan = toplam.subtract(odenen);
        return new HesapDto(konaklamaId, odaTutari, hizmetTutari, toplam, odenen, kalan);
    }

    public Integer checkout(
            Integer konaklamaId, Integer personelId, BigDecimal tutar, OdemeTuru odemeTuru) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("p_konaklama_id", konaklamaId, Types.INTEGER)
                .addValue("p_personel_id", personelId, Types.INTEGER)
                .addValue("p_tutar", tutar, Types.DECIMAL)
                .addValue("p_odeme_turu", odemeTuru.name(), Types.VARCHAR);
        Map<String, Object> out = spCheckout.execute(params);
        return toInt(out.get("p_odeme_id"));
    }

    public List<AylikRaporDto> aylikRapor(Integer yil) {
        return jdbcTemplate.query(
                SQL_SP_AYLIK_RAPOR,
                new Object[]{yil},
                new int[]{Types.INTEGER},
                (rs, rowNum) -> new AylikRaporDto(
                        rs.getInt("ay"),
                        rs.getInt("gun_sayisi"),
                        rs.getInt("kapasite_gece"),
                        rs.getInt("dolu_gece"),
                        rs.getBigDecimal("doluluk_orani"),
                        rs.getInt("odeme_adedi"),
                        rs.getBigDecimal("gelir")
                )
        );
    }

    private static Integer toInt(Object val) {
        return ((Number) Objects.requireNonNull(val, "SP OUT tamsayı değeri boş döndü")).intValue();
    }

    private static BigDecimal toBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(val.toString());
    }
}
