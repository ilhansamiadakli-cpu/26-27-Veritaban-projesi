package com.otel.dao;

import com.otel.dto.response.PersonelDto;
import com.otel.entity.enums.Gorev;
import com.otel.entity.enums.Rol;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class PersonelDao {

    private static final String SQL_FIND_ALL = """
            SELECT p.id, p.ad, p.soyad, p.gorev, p.ise_giris_tarihi, k.kullanici_adi
              FROM personel p
              LEFT JOIN kullanici k ON k.personel_id = p.id
             WHERE (? IS NULL OR p.gorev = ?)
             ORDER BY p.id ASC
            """;

    private static final String SQL_FIND_BY_ID = """
            SELECT p.id, p.ad, p.soyad, p.gorev, p.ise_giris_tarihi, k.kullanici_adi
              FROM personel p
              LEFT JOIN kullanici k ON k.personel_id = p.id
             WHERE p.id = ?
            """;

    private static final String SQL_FIND_GOREV_BY_ID = "SELECT gorev FROM personel WHERE id = ?";

    private static final String SQL_INSERT_PERSONEL = """
            INSERT INTO personel (ad, soyad, gorev, ise_giris_tarihi)
            VALUES (?, ?, ?, ?)
            """;

    private static final String SQL_INSERT_KULLANICI = """
            INSERT INTO kullanici (kullanici_adi, sifre_hash, rol, misafir_id, personel_id)
            VALUES (?, ?, ?, NULL, ?)
            """;

    private static final String SQL_UPDATE_PERSONEL = """
            UPDATE personel
               SET ad = ?, soyad = ?, gorev = ?, ise_giris_tarihi = ?
             WHERE id = ?
            """;

    private static final String SQL_DELETE_KULLANICI_BY_PERSONEL =
            "DELETE FROM kullanici WHERE personel_id = ?";

    private static final String SQL_DELETE_PERSONEL = "DELETE FROM personel WHERE id = ?";

    private final JdbcTemplate jdbcTemplate;

    public PersonelDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<PersonelDto> findAll(Gorev gorev) {
        String gorevStr = gorev != null ? gorev.name() : null;
        return jdbcTemplate.query(
                SQL_FIND_ALL,
                new Object[]{gorevStr, gorevStr},
                new int[]{Types.VARCHAR, Types.VARCHAR},
                PersonelDao::mapRow
        );
    }

    public Optional<PersonelDto> findById(Integer id) {
        List<PersonelDto> rows = jdbcTemplate.query(SQL_FIND_BY_ID, PersonelDao::mapRow, id);
        return rows.stream().findFirst();
    }

    public Optional<Gorev> findGorevById(Integer personelId) {
        List<Gorev> rows = jdbcTemplate.query(
                SQL_FIND_GOREV_BY_ID,
                (rs, rowNum) -> Gorev.valueOf(rs.getString("gorev")),
                personelId
        );
        return rows.stream().findFirst();
    }

    public Integer insertPersonel(String ad, String soyad, Gorev gorev, LocalDate iseGirisTarihi) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    SQL_INSERT_PERSONEL, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, ad);
            ps.setString(2, soyad);
            ps.setString(3, gorev.name());
            ps.setDate(4, Date.valueOf(iseGirisTarihi));
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Personel kimliği üretilemedi").intValue();
    }

    public Integer insertPersonelKullanici(String kullaniciAdi, String sifreHash, Rol rol, Integer personelId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    SQL_INSERT_KULLANICI, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, kullaniciAdi);
            ps.setString(2, sifreHash);
            ps.setString(3, rol.name());
            ps.setInt(4, personelId);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey(), "Kullanıcı kimliği üretilemedi").intValue();
    }

    public int updatePersonel(Integer id, String ad, String soyad, Gorev gorev, LocalDate iseGirisTarihi) {
        return jdbcTemplate.update(
                SQL_UPDATE_PERSONEL, ad, soyad, gorev.name(), Date.valueOf(iseGirisTarihi), id);
    }

    public int deleteKullaniciByPersonelId(Integer personelId) {
        return jdbcTemplate.update(SQL_DELETE_KULLANICI_BY_PERSONEL, personelId);
    }

    public int deletePersonel(Integer id) {
        return jdbcTemplate.update(SQL_DELETE_PERSONEL, id);
    }

    private static PersonelDto mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new PersonelDto(
                rs.getInt("id"),
                rs.getString("ad"),
                rs.getString("soyad"),
                Gorev.valueOf(rs.getString("gorev")),
                rs.getDate("ise_giris_tarihi").toLocalDate(),
                rs.getString("kullanici_adi")
        );
    }
}
