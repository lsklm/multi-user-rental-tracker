import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

public class MainTest {
    private SQLite db;
    private Path databasePath;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        this.databasePath = tempDir.resolve("test.db");
        this.db = new SQLite(databasePath);
        Connection connection = db.getConnection();

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE,
                        password TEXT DEFAULT NULL,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
                    """);
        }
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
    }

    @Test
    void usesDefaultDatabasePathWhenNotProvided(){
        Path result = Main.resolveDatabasePath(new String[0]);

        assertEquals(Path.of("data/rental-tracker.db"), result);
    }

    @Test
    void databasePathProvided(){
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setIn(new ByteArrayInputStream(("siim\n5\n").getBytes(StandardCharsets.UTF_8)));

                Main.main(new String[]{databasePath.toString()});
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("=== Rental tracker ==="));
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void databasePathInvalid() throws IOException {
        Path file = tempDir.resolve("not-a-directory");
        Files.createFile(file);
        Path database = file.resolve("test.db");

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            AtomicInteger exitCode = new AtomicInteger(-1);
            Main.main(new String[]{database.toString()}, exitCode::set);
            assertEquals(1, exitCode.get());
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Unable to connect to database."));
    }
}
