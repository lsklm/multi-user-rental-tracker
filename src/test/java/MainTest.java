import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.UserRepository;
import service.UserService;

import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;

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
    void reportsFailureWhenPasswordEntryHasNoConsole(){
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
            assertTrue(errors.toString(StandardCharsets.UTF_8).contains("An unexpected error occurred."));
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

        assertTrue(printed.contains("Unable to start database: " + database));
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

    private static Connection openConnection(Path path) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + path);
    }

    @FunctionalInterface
    private interface ConnectionCall {
        Object invoke(
                Connection real,
                java.lang.reflect.Method method,
                Object[] arguments
        ) throws Throwable;
    }

    private static Connection wrapConnection(
            Connection real,
            ConnectionCall handler
    ) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, arguments) -> {
                    try {
                        return handler.invoke(real, method, arguments);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }
        );
    }

    private String assertRunFails(
            Path logPath,
            String[] args,
            SQLite.ConnectionFactory factory
    ) throws Exception {
        String previousPath = System.getProperty("rental.log.path");
        InputStream originalInput = System.in;
        PrintStream originalError = System.err;
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        UserService users = new UserService(
                new UserRepository(db.getConnection())
        );

        try (PrintStream capturedError =
                     new PrintStream(errors, true, StandardCharsets.UTF_8)) {
            System.setProperty("rental.log.path", logPath.toString());
            System.setIn(new ByteArrayInputStream(
                    "1\nsiim\n5\n".getBytes(StandardCharsets.UTF_8)
            ));
            System.setErr(capturedError);

            users.register("siim", "test-password");

            assertEquals(
                    1,
                    Main.run(
                            args,
                            factory,
                            prompt -> "test-password".toCharArray()
                    )
            );
        } finally {
            System.setIn(originalInput);
            System.setErr(originalError);

            if (previousPath == null) {
                System.clearProperty("rental.log.path");
            } else {
                System.setProperty("rental.log.path", previousPath);
            }
        }

        return errors.toString(StandardCharsets.UTF_8);
    }

    @Test
    void reportsStartupLoggingFailure() throws Exception {
        Path blockedParent = tempDir.resolve("blocked-log-parent");
        Files.writeString(blockedParent, "blocked");

        String errors = assertRunFails(
                blockedParent.resolve("app.log"),
                new String[]{databasePath.toString()},
                MainTest::openConnection
        );

        assertTrue(errors.contains("Unable to write application logs."));
    }

    @Test
    void reportsFailureWhenFatalErrorCannotBeLogged() throws Exception {
        Path blockedParent = tempDir.resolve("blocked-parent");
        Files.writeString(blockedParent, "blocked");

        String errors = assertRunFails(
                blockedParent.resolve("app.log"),
                new String[]{blockedParent.resolve("database.db").toString()},
                MainTest::openConnection
        );

        assertTrue(errors.contains("Unable to start database"));
        assertTrue(errors.contains("Unable to write the error log."));
    }

    @Test
    void logsUnexpectedPathFailure() throws Exception {
        Path logPath = tempDir.resolve("unexpected.log");

        String errors = assertRunFails(
                logPath,
                new String[]{"invalid\u0000path"},
                MainTest::openConnection
        );

        assertTrue(errors.contains("An unexpected error occurred."));

        String log = Files.readString(logPath);
        assertTrue(log.contains("app.unexpected"));
        assertTrue(log.contains("java.nio.file.InvalidPathException"));
    }

    @Test
    void logsDatabaseCloseFailure() throws Exception {
        Path logPath = tempDir.resolve("close-failure.log");

        String errors = assertRunFails(
                logPath,
                new String[]{databasePath.toString()},
                path -> wrapConnection(
                        openConnection(path),
                        (real, method, arguments) -> {
                            if (method.getName().equals("close")) {
                                real.close();
                                throw new SQLException(
                                        "Simulated close failure", "08006", 99
                                );
                            }
                            return method.invoke(real, arguments);
                        }
                )
        );

        assertTrue(errors.contains("Unable to close the database"));

        String log = Files.readString(logPath);
        assertTrue(log.contains("op=database.close"));
        assertTrue(log.contains("sql_state=08006"));
        assertTrue(log.contains("vendor_code=99"));
    }

    @Test
    void reportsLoggingFailureDuringShutdown() throws Exception {
        Path blockedParent = tempDir.resolve("blocked-shutdown-parent");
        Files.writeString(blockedParent, "blocked");

        String errors = assertRunFails(
                tempDir.resolve("shutdown.log"),
                new String[]{databasePath.toString()},
                path -> wrapConnection(
                        openConnection(path),
                        (real, method, arguments) -> {
                            if (method.getName().equals("close")) {
                                real.close();

                                // SQLite logs after closing the connection.
                                System.setProperty(
                                        "rental.log.path",
                                        blockedParent.resolve("app.log").toString()
                                );
                                return null;
                            }
                            return method.invoke(real, arguments);
                        }
                )
        );

        assertTrue(errors.contains("Unable to write application logs."));
    }
    @Test
    void reportsAuthenticationRepositoryFailureAndClosesConnection() throws Exception {
        String previousPath = System.getProperty("rental.log.path");
        InputStream previousInput = System.in;
        PrintStream previousError = System.err;
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        Path log = tempDir.resolve("authentication-failure.log");
        java.util.concurrent.atomic.AtomicReference<Connection> opened = new java.util.concurrent.atomic.AtomicReference<>();
        try (PrintStream captured = new PrintStream(errors, true, StandardCharsets.UTF_8)) {
            System.setProperty("rental.log.path", log.toString());
            System.setIn(new ByteArrayInputStream("1\nsiim\n".getBytes(StandardCharsets.UTF_8)));
            System.setErr(captured);
            int code = Main.run(new String[]{databasePath.toString()}, path -> {
                Connection connection = openConnection(path);
                opened.set(connection);
                return connection;
            }, prompt -> {
                try (Statement statement = opened.get().createStatement()) {
                    statement.execute("DROP TABLE users");
                } catch (SQLException e) {
                    throw new AssertionError(e);
                }
                return "password".toCharArray();
            });
            assertEquals(1, code);
            assertTrue(opened.get().isClosed());
            assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Unable to complete the database operation."));
            String entry = Files.readString(log);
            assertTrue(entry.contains("ERROR | db.query"));
            assertTrue(entry.contains("op=session.authenticate"));
            assertTrue(entry.contains("connection.closed"));
        } finally {
            System.setIn(previousInput);
            System.setErr(previousError);
            if (previousPath == null) System.clearProperty("rental.log.path");
            else System.setProperty("rental.log.path", previousPath);
        }
    }

}
