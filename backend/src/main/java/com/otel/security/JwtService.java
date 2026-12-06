package com.otel.security;

import com.otel.entity.enums.Rol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    public record JwtToken(String token, LocalDateTime bitisZamani) {
    }

    private final SecretKey secretKey;
    private final long expirationMinutes;
    private final Clock clock;

    public JwtService(
            @Value("${app.jwt.secret}") String base64Secret,
            @Value("${app.jwt.expiration-minutes:480}") long expirationMinutes,
            Clock clock) {
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.expirationMinutes = expirationMinutes;
        this.clock = clock;
    }

    public JwtToken generateToken(AppPrincipal principal) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(expirationMinutes, ChronoUnit.MINUTES);

        String token = Jwts.builder()
                .subject(String.valueOf(principal.id()))
                .claim("kullaniciAdi", principal.kullaniciAdi())
                .claim("rol", principal.rol().name())
                .claim("misafirId", principal.misafirId())
                .claim("personelId", principal.personelId())
                .claim("adSoyad", principal.adSoyad())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();

        LocalDateTime bitisZamani = LocalDateTime.ofInstant(expiresAt, clock.getZone())
                .truncatedTo(ChronoUnit.SECONDS);
        return new JwtToken(token, bitisZamani);
    }

    public AppPrincipal parseAndValidate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Integer id = Integer.valueOf(claims.getSubject());
        String kullaniciAdi = claims.get("kullaniciAdi", String.class);
        Rol rol = Rol.valueOf(claims.get("rol", String.class));
        Integer misafirId = toInteger(claims.get("misafirId"));
        Integer personelId = toInteger(claims.get("personelId"));
        String adSoyad = claims.get("adSoyad", String.class);

        return new AppPrincipal(id, kullaniciAdi, rol, misafirId, personelId, adSoyad);
    }

    private static Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number num) {
            return num.intValue();
        }
        return Integer.valueOf(value.toString());
    }
}
