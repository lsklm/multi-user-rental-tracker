package service;

import domain.User;
import exceptions.InvalidInputException;
import exceptions.RepositoryException;
import infrastructure.PasswordHasher;
import infrastructure.SQLite;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.UserRepository;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SampleUserSeederTest {
    @TempDir
    Path directory;

    @Test
    void seedsAccountsAndPreservesLegacyReferencesAndExistingPasswords() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("seed.db"))) {
            Connection connection = database.getConnection();
            UserRepository users = new UserRepository(connection);
            User legacy = users.create("legacy", null);
            User renter = users.create("renter", null);
            String existingHash = new PasswordHasher().hash("existing password");
            User existing = users.create("liisa", existingHash);
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO listed_items (owner_id, item_name, description, cost_per_day, status) "
                        + "VALUES (" + legacy.id() + ", 'Drill', 'Tool', 1, 'available')");
                statement.executeUpdate("INSERT INTO rentals (item_id, renter_id, end_time, status) "
                        + "VALUES (1, " + renter.id() + ", '2030-01-01', 'active')");
            }
            List<char[]> inputs = new ArrayList<>();

            SampleUserSeeder.seed(connection, username -> {
                char[] input = ("password for " + username).toCharArray();
                inputs.add(input);
                return input;
            });

            List<User> result = users.findAll();
            assertEquals(6, result.size());
            assertEquals(existingHash, users.findById(existing.id()).orElseThrow().password());
            for (User user : result) {
                if (user.id() != existing.id()) {
                    assertTrue(new PasswordHasher().verify("password for " + user.username(), user.password()));
                }
            }
            for (char[] input : inputs) {
                for (char value : input) {
                    assertEquals('\0', value);
                }
            }
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SELECT owner_id FROM listed_items")) {
                assertTrue(resultSet.next());
                assertEquals(legacy.id(), resultSet.getInt(1));
            }
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SELECT renter_id FROM rentals")) {
                assertTrue(resultSet.next());
                assertEquals(renter.id(), resultSet.getInt(1));
            }
            SampleUserSeeder.seed(connection, username -> {
                fail("Existing passwords must not be reset");
                return null;
            });
            assertEquals(result, users.findAll());
        }
    }

    @Test
    void createsSampleAccountsOnFreshDatabase() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("fresh.db"))) {
            SampleUserSeeder.seed(database.getConnection(), username -> "sample password".toCharArray());
            List<User> users = new UserRepository(database.getConnection()).findAll();
            assertEquals(List.of("liisa", "meelis", "marili", "siim"),
                    users.stream().map(User::username).toList());
            for (User user : users) {
                assertTrue(new PasswordHasher().verify("sample password", user.password()));
            }
        }
    }

    @Test
    void rollsBackAllChangesIfPasswordIsInvalidOrInputEnds() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("rollback.db"))) {
            Connection connection = database.getConnection();
            UserRepository users = new UserRepository(connection);
            users.create("legacy", null);

            assertThrows(InvalidInputException.class,
                    () -> SampleUserSeeder.seed(connection, username ->
                            username.equals("legacy") ? "valid password".toCharArray() : " ".toCharArray()));
            assertNull(users.findByUsername("legacy").orElseThrow().password());
            assertEquals(1, users.findAll().size());
            assertTrue(connection.getAutoCommit());

            assertThrows(IllegalArgumentException.class, () -> SampleUserSeeder.seed(connection, username -> null));
            assertNull(users.findByUsername("legacy").orElseThrow().password());

            assertThrows(InvalidInputException.class,
                    () -> SampleUserSeeder.seed(connection, username -> "a".repeat(73).toCharArray()));
            assertNull(users.findByUsername("legacy").orElseThrow().password());
            assertEquals(1, users.findAll().size());
        }
    }

    @Test
    void rollsBackWhenDatabaseRejectsSeedAndRejectsNestedTransactions() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("failure.db"))) {
            Connection connection = database.getConnection();
            UserRepository users = new UserRepository(connection);
            users.create("legacy", null);
            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TRIGGER reject_sample BEFORE INSERT ON users
                        BEGIN SELECT RAISE(ABORT, 'rejected'); END
                        """);
            }
            assertThrows(RepositoryException.class,
                    () -> SampleUserSeeder.seed(connection, username -> "valid password".toCharArray()));
            assertNull(users.findByUsername("legacy").orElseThrow().password());
            assertTrue(connection.getAutoCommit());
            connection.setAutoCommit(false);
            assertThrows(IllegalStateException.class,
                    () -> SampleUserSeeder.seed(connection, username -> "valid password".toCharArray()));
            connection.rollback();
            connection.setAutoCommit(true);
        }
    }

    @Test
    void reportsRepositoryFailuresAndDoesNotOverwriteChangedAccounts() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("repository.db"))) {
            Connection connection = database.getConnection();
            UserRepository users = new UserRepository(connection);
            User legacy = users.create("legacy", null);
            users.setPasswordHashForLegacyUser(legacy, new PasswordHasher().hash("password"));
            assertThrows(RepositoryException.class,
                    () -> users.setPasswordHashForLegacyUser(legacy, new PasswordHasher().hash("another password")));
            try (Statement statement = connection.createStatement()) {
                statement.execute("DROP TABLE users");
            }
            assertThrows(RepositoryException.class, users::findAll);
            assertThrows(RepositoryException.class,
                    () -> users.setPasswordHashForLegacyUser(legacy, "unused"));
        }
    }
    @Test
    void replacesBlankLegacyPasswordWithHash() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("blank.db"))) {
            Connection connection = database.getConnection();
            new UserRepository(connection).create("liisa", "  ");
            SampleUserSeeder.seed(connection, username -> "password".toCharArray());
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT password FROM users WHERE username='liisa'")) {
                assertTrue(result.next());
                assertTrue(new PasswordHasher().verify("password", result.getString(1)));
            }
        }
    }

    @Test
    void preservesOriginalFailureIfRollbackAlsoFails() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("rollback-failure.db"))) {
            Connection real = database.getConnection();
            java.sql.SQLException rollbackFailure = new java.sql.SQLException("Rollback failed");
            Connection wrapped = faultConnection(real, "rollback", rollbackFailure);
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> SampleUserSeeder.seed(wrapped, username -> null));
            assertEquals("Password input was cancelled", error.getMessage());
            assertArrayEquals(new Throwable[]{rollbackFailure}, error.getSuppressed());
            real.rollback();
            real.setAutoCommit(true);
            assertNoUsers(real);
        }
    }

    @Test
    void rollsBackAndPreservesOriginalFailureIfAutoCommitRestoreFails() throws Exception {
        try (SQLite database = new SQLite(directory.resolve("restore-failure.db"))) {
            Connection real = database.getConnection();
            java.sql.SQLException restoreFailure = new java.sql.SQLException("Restore failed");
            Connection wrapped = faultConnection(real, "setAutoCommit", restoreFailure);
            InvalidInputException error = assertThrows(InvalidInputException.class,
                    () -> SampleUserSeeder.seed(wrapped, username ->
                            (username.equals("liisa") ? "password" : " ").toCharArray()));
            assertEquals("password.blank", error.getError());
            assertArrayEquals(new Throwable[]{restoreFailure}, error.getSuppressed());
            real.setAutoCommit(true);
            assertNoUsers(real);
        }
    }

    // Only the chosen JDBC cleanup operation fails; all data operations use real SQLite.
    private static Connection faultConnection(Connection real, String operation, java.sql.SQLException failure) {
        return (Connection) java.lang.reflect.Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                    if (method.getName().equals(operation)
                            && (!operation.equals("setAutoCommit") || Boolean.TRUE.equals(args[0]))) {
                        throw failure;
                    }
                    try {
                        return method.invoke(real, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    private static void assertNoUsers(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM users")) {
            assertTrue(result.next());
            assertEquals(0, result.getInt(1));
        }
    }

}
