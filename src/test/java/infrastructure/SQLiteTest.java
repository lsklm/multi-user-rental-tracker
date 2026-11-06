package infrastructure;

import exceptions.RepositoryException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class SQLiteTest {

    @TempDir
    Path tempDir;

    @Test
    void reportsInitializationFailureForInvalidDatabase() throws Exception {
        Path path = tempDir.resolve("invalid.db");
        Files.writeString(path, "This is not a SQLite database.");

        RepositoryException exception = assertThrows(
                RepositoryException.class,
                () -> {
                    try (SQLite ignored = new SQLite(path)) {
                        fail("Invalid database should not initialize");
                    }
                });

        assertEquals("Could not initialize database: " + path, exception.getMessage());
        assertNotNull(exception.getCause());
    }

    @Test
    void preservesCloseFailureWhenInitializationFails() throws Exception {
        Path path = tempDir.resolve("invalid.db");
        Files.writeString(path, "This is not a SQLite database.");

        SQLException closeFailure =
                new SQLException("forced close failure");

        try (Connection real = DriverManager.getConnection(
                "jdbc:sqlite:" + path)) {

            Connection wrapped = (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> {
                        if (method.getName().equals("close")) {
                            real.close();
                            throw closeFailure;
                        }

                        try {
                            return method.invoke(real, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    });

            RepositoryException exception = assertThrows(
                    RepositoryException.class,
                    () -> {
                        try (SQLite ignored =
                                     new SQLite(path, unused -> wrapped)) {
                            fail("Initialization should fail");
                        }
                    });

            assertEquals(
                    "Could not initialize database: " + path,
                    exception.getMessage());

            assertArrayEquals(
                    new Throwable[]{closeFailure},
                    exception.getCause().getSuppressed());

            assertTrue(real.isClosed());
        }
    }
}