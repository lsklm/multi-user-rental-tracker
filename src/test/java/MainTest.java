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
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        PrintStream originalError = System.err;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8);
                 PrintStream capturedError = new PrintStream(errors, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setErr(capturedError);
                System.setIn(new ByteArrayInputStream(("1\nsiim\n").getBytes(StandardCharsets.UTF_8)));

                AtomicInteger exitCode = new AtomicInteger(-1);
                Main.main(new String[]{databasePath.toString()}, exitCode::set);
                assertEquals(1, exitCode.get());
            } finally {
                System.setOut(originalOutput);
                System.setErr(originalError);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertFalse(printed.contains("=== Rental tracker ==="));
            assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Password entry requires an interactive console."));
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
        PrintStream originalError = System.err;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setErr(capturedOutput);

            AtomicInteger exitCode = new AtomicInteger(-1);
            Main.main(new String[]{database.toString()}, exitCode::set);
            assertEquals(1, exitCode.get());
        } finally {
            System.setErr(originalError);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Unable to open or initialize database: " + database));
    }


    @Test
    void reportsFailureWhenFirstLoginReachesEOF() throws Exception {
        InputStream originalInput = System.in;
        PrintStream originalError = System.err;
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        try (PrintStream capturedError = new PrintStream(errors, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(new byte[0]));
            System.setErr(capturedError);

            AtomicInteger exitCode = new AtomicInteger(-1);

            Main.main(
                    new String[]{databasePath.toString()},
                    exitCode::set);

            assertEquals(1, exitCode.get());
        } finally {
            System.setIn(originalInput);
            System.setErr(originalError);
        }

        assertTrue(errors.toString(StandardCharsets.UTF_8)
                .contains("Cannot log in."));

        try (Statement statement = db.getConnection().createStatement();
            var result = statement.executeQuery("SELECT COUNT(*) FROM users"
            )) {
            assertTrue(result.next());
            assertEquals(0, result.getInt(1));
        }
    }
}
