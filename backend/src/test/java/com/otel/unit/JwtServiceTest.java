package com.otel.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.otel.entity.enums.Rol;
import com.otel.security.AppPrincipal;
import com.otel.security.JwtService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "ZGV2LXNlY3JldC1rZXktZW4tYXotMzItYnl0ZS1vbG1hbGktb3RlbC1wcm9qZXNp";
    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    @Test
    void generatesAndParsesAllClaims() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ISTANBUL);
        JwtService jwtService = new JwtService(TEST_SECRET, 480, fixedClock);
        AppPrincipal expected = new AppPrincipal(4, "misafir01", Rol.MISAFIR, 1, null, "Ahmet Aydın");

        JwtService.JwtToken jwt = jwtService.generateToken(expected);
        AppPrincipal parsed = jwtService.parseAndValidate(jwt.token());

        assertThat(parsed).isEqualTo(expected);
        assertThat(jwt.bitisZamani()).isEqualTo(
                fixedClock.instant().atZone(ISTANBUL).toLocalDateTime().plusMinutes(480));
    }

    @Test
    void rejectsExpiredToken() {
        Clock issueClock = Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ISTANBUL);
        Clock laterClock = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ISTANBUL);
        JwtService issuer = new JwtService(TEST_SECRET, 60, issueClock);
        JwtService verifier = new JwtService(TEST_SECRET, 60, laterClock);

        String token = issuer.generateToken(
                new AppPrincipal(2, "resepsiyon1", Rol.RESEPSIYON, null, 1, "Ayşe Demir")).token();

        assertThatThrownBy(() -> verifier.parseAndValidate(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rejectsTamperedToken() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ISTANBUL);
        JwtService jwtService = new JwtService(TEST_SECRET, 480, fixedClock);
        String token = jwtService.generateToken(
                new AppPrincipal(1, "yonetici", Rol.YONETICI, null, 5, "Zeynep Arslan")).token();
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered))
                .isInstanceOf(JwtException.class);
    }
}
