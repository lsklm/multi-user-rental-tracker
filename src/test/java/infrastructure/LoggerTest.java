package infrastructure;

import domain.LogLine;
import domain.Severity;
import exceptions.InfrastructureException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LoggerTest {
    @TempDir
    Path tempDir;

    private String previousLogPath;

    @BeforeEach
    void rememberLogPath() {
        previousLogPath = System.getProperty("rental.log.path");
    }

    @AfterEach
    void restoreLogPath() {
        if (previousLogPath == null) {
            System.clearProperty("rental.log.path");
        } else {
            System.setProperty("rental.log.path", previousLogPath);
        }
    }

    @Test
    void createsDirectoriesAndAppendsEntries() throws Exception {
        Path logPath = tempDir.resolve("nested/app.log");
        System.setProperty("rental.log.path", logPath.toString());

        Instant timestamp = Instant.parse("2026-03-15T02:14:08Z");

        Logger.writeLog(new LogLine(
                timestamp,
                Severity.INFO,
                "rental.created",
                "rental_id=42 item_id=7 renter_id=3"
        ));
        Logger.writeLog(new LogLine(
                timestamp,
                Severity.WARN,
                "validation.failed",
                "entity=Item error=cost.negative"
        ));

        assertEquals(
                List.of(
                        "2026-03-15T02:14:08Z | INFO | rental.created"
                                + " | rental_id=42 item_id=7 renter_id=3",
                        "2026-03-15T02:14:08Z | WARN | validation.failed"
                                + " | entity=Item error=cost.negative"
                ),
                Files.readAllLines(logPath)
        );
    }

    @Test
    void doesntCreateAFolderWhenNotProvided() throws Exception {
        String uuid = UUID.randomUUID().toString();
        Path logPath = Path.of("test-"+ uuid + ".log");
        System.setProperty("rental.log.path", logPath.toString());

        Instant timestamp = Instant.parse("2026-03-15T02:14:08Z");

        try {
            Logger.writeLog(new LogLine(
                    timestamp,
                    Severity.INFO,
                    "rental.created",
                    "rental_id=42 item_id=7 renter_id=3"
            ));
            Logger.writeLog(new LogLine(
                    timestamp,
                    Severity.WARN,
                    "validation.failed",
                    "entity=Item error=cost.negative"
            ));

            assertEquals(
                    List.of(
                            "2026-03-15T02:14:08Z | INFO | rental.created"
                                    + " | rental_id=42 item_id=7 renter_id=3",
                            "2026-03-15T02:14:08Z | WARN | validation.failed"
                                    + " | entity=Item error=cost.negative"
                    ),
                    Files.readAllLines(logPath)
            );
        } finally {
            Files.deleteIfExists(logPath);
        }
    }

    @Test
    void reportsDirectoryCreationFailure() throws Exception {
        Path blockedParent = tempDir.resolve("regular-file");
        Files.writeString(blockedParent, "blocked");

        System.setProperty(
                "rental.log.path",
                blockedParent.resolve("app.log").toString()
        );

        InfrastructureException error = assertThrows(
                InfrastructureException.class,
                () -> Logger.writeLog(sampleEntry())
        );

        assertTrue(error.getMessage()
                .startsWith("Unable to create directory"));
        assertInstanceOf(IOException.class, error.getCause());
    }

    @Test
    void reportsFileOpeningFailure() throws Exception {
        Path directory = tempDir.resolve("directory");
        Files.createDirectory(directory);

        // Opening a directory as a log file must fail.
        System.setProperty("rental.log.path", directory.toString());

        InfrastructureException error = assertThrows(
                InfrastructureException.class,
                () -> Logger.writeLog(sampleEntry())
        );

        assertTrue(error.getMessage().startsWith("Unable to write to"));
        assertInstanceOf(IOException.class, error.getCause());
    }

    @Test
    void escapesSpecialCharactersInFields() {
        assertEquals(
                "value=a\\\\b\\\"c\\r\\n\\t",
                Logger.field("value", "a\\b\"c\r\n\t")
        );
        assertEquals("value=null", Logger.field("value", null));
    }

    @Test
    void formatsExceptionWithoutCauseOrStackTrace() {
        RuntimeException error = new RuntimeException("Internal detail");
        error.setStackTrace(new StackTraceElement[0]);

        assertEquals(
                "exception=java.lang.RuntimeException"
                        + " cause=none"
                        + " location=unknown",
                Logger.exceptionContext(error)
        );
    }

    @Test
    void formatsCauseAndSuppressedExceptions() {
        IOException cause = new IOException("Database unavailable");
        RuntimeException error = new RuntimeException("Failed", cause);

        error.setStackTrace(new StackTraceElement[]{
                new StackTraceElement(
                        "example.Service", "run", "Service.java", 12
                )
        });

        IOException cleanupError = new IOException("Cleanup failed");
        cleanupError.setStackTrace(new StackTraceElement[]{
                new StackTraceElement(
                        "example.Database", "close", "Database.java", 34
                )
        });

        IllegalStateException secondCleanupError =
                new IllegalStateException("Second cleanup failed");
        secondCleanupError.setStackTrace(new StackTraceElement[0]);

        error.addSuppressed(cleanupError);
        error.addSuppressed(secondCleanupError);

        assertEquals(
                "exception=java.lang.RuntimeException"
                        + " cause=java.io.IOException"
                        + " location=example.Service.run(Service.java:12)"
                        + " suppressed_0_exception=java.io.IOException"
                        + " suppressed_0_location="
                        + "example.Database.close(Database.java:34)"
                        + " suppressed_1_exception="
                        + "java.lang.IllegalStateException"
                        + " suppressed_1_location=unknown",
                Logger.exceptionContext(error)
        );
    }

    @Test
    void exceptionContextDoesNotLogMessagesContainingCredentials()
            throws Exception {
        String password = "secret-password-for-test";
        String hash = "$2b$12$test-hash-marker";

        RuntimeException error = new RuntimeException(
                password, new IOException(hash)
        );
        error.addSuppressed(new IOException(password + hash));

        Path logPath = tempDir.resolve("credentials.log");
        System.setProperty("rental.log.path", logPath.toString());

        Logger.writeLog(new LogLine(
                Severity.ERROR,
                "app.unexpected",
                Logger.exceptionContext(error)
        ));

        String log = Files.readString(logPath);
        assertTrue(log.contains("ERROR"));
        assertTrue(log.contains("app.unexpected"));
        assertFalse(log.contains(password));
        assertFalse(log.contains(hash));
    }

    private static LogLine sampleEntry() {
        return new LogLine(
                Severity.INFO,
                "test.event",
                "test_id=1"
        );
    }
}
