package com.otel.dao;

import com.otel.dto.response.PersonelDto;
import com.otel.entity.enums.Gorev;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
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

    private static final String SQL_FIND_GOREV_BY_ID = "SELECT gorev FROM personel WHERE id = ?";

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
                (rs, rowNum) -> new PersonelDto(
                        rs.getInt("id"),
                        rs.getString("ad"),
                        rs.getString("soyad"),
                        Gorev.valueOf(rs.getString("gorev")),
                        rs.getDate("ise_giris_tarihi").toLocalDate(),
                        rs.getString("kullanici_adi")
                )
        );
    }

    public Optional<Gorev> findGorevById(Integer personelId) {
        List<Gorev> rows = jdbcTemplate.query(
                SQL_FIND_GOREV_BY_ID,
                (rs, rowNum) -> Gorev.valueOf(rs.getString("gorev")),
                personelId
        );
        return rows.stream().findFirst();
    }
}
