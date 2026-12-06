package com.otel.dao;

import com.otel.entity.enums.KimlikTuru;
import com.otel.entity.enums.Rol;
import java.sql.Date;
import java.sql.PreparedStatement;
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
public class AuthDao {

    public record AuthUserRecord(
            Integer id,
            String kullaniciAdi,
            String sifreHash,
            Rol rol,
            Integer misafirId,
            Integer personelId,
            String adSoyad
    ) {
    }

    private static final String SQL_FIND_BY_KULLANICI_ADI = """
            SELECT k.id,
                   k.kullanici_adi,
                   k.sifre_hash,
                   k.rol,
                   k.misafir_id,
                   k.personel_id,
                   COALESCE(CONCAT(m.ad, ' ', m.soyad), CONCAT(p.ad, ' ', p.soyad)) AS ad_soyad
              FROM kullanici k
              LEFT JOIN misafir m ON m.id = k.misafir_id
              LEFT JOIN personel p ON p.id = k.personel_id
             WHERE k.kullanici_adi = ?
            """;

    private static final String SQL_INSERT_MISAFIR = """
            INSERT INTO misafir (ad, soyad, kimlik_turu, kimlik_no, telefon, eposta, dogum_tarihi)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_INSERT_KULLANICI_MISAFIR = """
            INSERT INTO kullanici (kullanici_adi, sifre_hash, rol, misafir_id, personel_id)
            VALUES (?, ?, 'MISAFIR', ?, NULL)
            """;

    private final JdbcTemplate jdbcTemplate;

    public AuthDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<AuthUserRecord> findByKullaniciAdi(String kullaniciAdi) {
        List<AuthUserRecord> rows = jdbcTemplate.query(
                SQL_FIND_BY_KULLANICI_ADI,
                (rs, rowNum) -> new AuthUserRecord(
                        rs.getInt("id"),
                        rs.getString("kullanici_adi"),
                        rs.getString("sifre_hash"),
                        Rol.valueOf(rs.getString("rol")),
                        (Integer) rs.getObject("misafir_id", Integer.class),
                        (Integer) rs.getObject("personel_id", Integer.class),
                        rs.getString("ad_soyad")
                ),
                kullaniciAdi
        );
        return rows.stream().findFirst();
    }

    public Integer insertMisafir(
            String ad,
            String soyad,
            KimlikTuru kimlikTuru,
            String kimlikNo,
            String telefon,
            String eposta,
            LocalDate dogumTarihi) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(SQL_INSERT_MISAFIR, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, ad);
            ps.setString(2, soyad);
            ps.setString(3, kimlikTuru.name());
            ps.setString(4, kimlikNo);
            ps.setString(5, telefon);
            ps.setString(6, eposta);
            ps.setDate(7, Date.valueOf(dogumTarihi));
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Misafir kimliği üretilemedi").intValue();
    }

    public Integer insertMisafirKullanici(String kullaniciAdi, String sifreHash, Integer misafirId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    SQL_INSERT_KULLANICI_MISAFIR, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, kullaniciAdi);
            ps.setString(2, sifreHash);
            ps.setInt(3, misafirId);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Kullanıcı kimliği üretilemedi").intValue();
    }
}
