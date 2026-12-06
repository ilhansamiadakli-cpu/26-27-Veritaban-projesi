package com.otel;

import static org.assertj.core.api.Assertions.assertThat;

import com.otel.exception.SqlErrorTranslator;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class OtelApplicationTest {

    @Autowired
    private Clock clock;

    @Autowired
    private SqlErrorTranslator sqlErrorTranslator;

    @Test
    void contextLoadsWithClockAndErrorTranslator() {
        assertThat(clock.getZone().getId()).isEqualTo("Europe/Istanbul");
        assertThat(sqlErrorTranslator).isNotNull();
    }
}
