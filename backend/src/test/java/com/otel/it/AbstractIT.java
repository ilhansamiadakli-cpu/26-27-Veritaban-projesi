package com.otel.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIT {

    private static final Object RESET_LOCK = new Object();
    private static volatile boolean dbInitialized = false;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void resetTestDatabaseOnce() throws IOException, InterruptedException {
        synchronized (RESET_LOCK) {
            if (dbInitialized) {
                return;
            }
            Path script = Path.of("..", "database", "reset_db.sh").toAbsolutePath().normalize();
            Process process = new ProcessBuilder("bash", script.toString(), "otel_db_test")
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalStateException("reset_db.sh otel_db_test basarisiz (" + exitCode + "): " + output);
            }
            dbInitialized = true;
        }
    }
}
