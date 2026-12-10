package service;

import domain.User;
import exceptions.*;
import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repository.UserRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {
    private SQLite db;
    private Path databaseFile;
    private Connection connection;
    private UserRepository userRepository;
    private UserService userService;

    @BeforeEach
    void setUp() throws Exception {
        databaseFile = Files.createTempFile("rental-tracker-test-", ".db");
        db = new SQLite(databaseFile);
        connection = db.getConnection();

        userRepository = new UserRepository(connection);
        userService = new UserService(userRepository);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
        if (databaseFile != null) {
            Files.deleteIfExists(databaseFile);
        }
    }

    @Test
    void authenticatesOwnerAgainAfterRestart() throws Exception {
        assertTrue(userService.getCurrentUser().isEmpty());
        User owner = userService.register("liisa", "password");
        userService.login("liisa", "password");

        assertEquals(1, owner.id());
        assertEquals("liisa", owner.username());
        userRepository.create("siim", null);

        db.close();
        db = new SQLite(databaseFile);
        connection = db.getConnection();
        userRepository = new UserRepository(connection);
        userService = new UserService(userRepository);

        assertTrue(userService.getCurrentUser().isEmpty());
        assertEquals(owner, userService.login("liisa", "password"));
        assertEquals(Optional.of(owner), userService.getCurrentUser());
        assertEquals(2, countUsers());

        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, username
                FROM users
                WHERE username = ?
                """)) {
            statement.setString(1, "liisa");

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(owner.id(), result.getInt("id"));
                assertEquals("liisa", result.getString("username"));
                assertFalse(result.next());
            }
        }
    }

    @Test
    void sessionUsesAuthenticatedUserAndClearsOnLogout() throws Exception {
        userService.register("liisa", "password");
        User another = userService.register("another", "password");
        userService.login("another", "password");
        assertEquals(Optional.of(another), userService.getCurrentUser());
        userService.logout();
        assertTrue(userService.getCurrentUser().isEmpty());
    }

    @Test
    void findsRegisteredRenterWithoutCreatingUsers() throws Exception {
        User created = userService.register("siim", "password");
        assertEquals(created, userService.getRegisteredUser("siim"));
        assertThrows(BusinessException.class, () -> userService.getRegisteredUser("unknown"));

        try (Statement statement = connection.createStatement();
            ResultSet result = statement.executeQuery("SELECT id, username FROM users")) {
            assertTrue(result.next());
            assertEquals(created.id(), result.getInt("id"));
            assertEquals("siim", result.getString("username"));
            assertFalse(result.next());
        }
    }

    @Test
    void findsUserByIdAndUsernameAndReturnsEmptyForUnknownValues() throws RepositoryException {
        User created = userRepository.create("siim", null);

        assertEquals(Optional.of(created), userRepository.findById(created.id()));
        assertEquals(Optional.of(created), userRepository.findByUsername("siim"));
        assertTrue(userRepository.findById(999).isEmpty());
        assertTrue(userRepository.findByUsername("unknown").isEmpty());
    }

    @Test
    void reportsDuplicateUsernamesAsConstraintViolations() throws RepositoryException, SQLException {
        User created = userRepository.create("siim", null);

        assertThrows(
                UniqueConstraintException.class,
                () -> userRepository.create("siim", null));

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT id, username FROM users")) {
            assertTrue(result.next());
            assertEquals(created.id(), result.getInt("id"));
            assertEquals("siim", result.getString("username"));
            assertFalse(result.next());
        }
    }

    @Test
    void wrapsDatabaseFailuresWithOperationContext() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE users");
        }

        assertTrue(assertThrows(RepositoryException.class, () -> userRepository.findById(1))
                .getMessage().contains("find user by id"));
        assertTrue(assertThrows(RepositoryException.class, () -> userRepository.findByUsername("liisa"))
                .getMessage().contains("find user by username"));
        assertTrue(assertThrows(RepositoryException.class, () -> userRepository.create("liisa", null))
                .getMessage().contains("create user"));
    }

    @Test
    void reportsWhenAnInsertDoesNotProduceAnId() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER ignore_user_insert
                    BEFORE INSERT ON users
                    BEGIN
                        SELECT RAISE(IGNORE);
                    END
                    """);
        }

        assertThrows(RepositoryException.class, () -> userRepository.create("ignored", null));
    }

    @Test
    void rejectsBlankUsernamesBeforeWriting() throws SQLException {
        assertThrows(InvalidInputException.class, () -> userService.getRegisteredUser(" "));
        assertThrows(InvalidInputException.class, () -> userService.register(null, "password"));
        assertEquals(0, countUsers());
    }

    @Test
    void registersUserWithHashedPasswordAndTimestamp() throws Exception {
        String password = "correct horse battery staple";
        User user = userService.register("siim", password);

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, username, password, created_at FROM users WHERE username = ?")) {
            statement.setString(1, "siim");
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(user.id(), result.getInt("id"));
                assertEquals(user.username(), result.getString("username"));
                String storedHash = result.getString("password");
                assertNotEquals(password, storedHash);
                assertTrue(storedHash.startsWith("$2a$"));
                assertTrue(org.mindrot.jbcrypt.BCrypt.checkpw(password, storedHash));
                assertEquals(storedHash, user.password());
                assertEquals(result.getString("created_at"), user.createdAt());
                assertNotNull(user.createdAt());
                assertFalse(user.toString().contains(storedHash));
                assertFalse(result.next());
            }
        }
        assertEquals(Optional.of(user), userRepository.findByUsername("siim"));
        assertEquals(Optional.of(user), userRepository.findById(user.id()));
    }

    @Test
    void rejectsDuplicateRegistrationWithoutChangingExistingUser() throws Exception {
        User original = userService.register("siim", "original password");

        BusinessException exception = assertThrows(BusinessException.class,
                () -> userService.register("siim", "another password"));

        assertEquals("Username is already taken", exception.getMessage());
        assertEquals(1, countUsers());
        assertEquals(Optional.of(original), userRepository.findByUsername("siim"));
    }

    @Test
    void authenticatesCorrectCredentialsAndRejectsInvalidCredentials() throws Exception {
        User user = userService.register("siim", "correct password");

        assertEquals(user, userService.login("siim", "correct password"));
        assertEquals("Invalid username or password", assertThrows(BusinessException.class,
                () -> userService.login("siim", "wrong password")).getMessage());
        assertTrue(userService.getCurrentUser().isEmpty());
        assertEquals("Invalid username or password", assertThrows(BusinessException.class,
                () -> userService.login("unknown", "correct password")).getMessage());
    }

    @Test
    void rejectsPasswordsOverBcryptByteLimitAtRegistrationAndLogin() throws Exception {
        String password = "\u00e9".repeat(36);
        User user = userService.register("siim", password);
        assertEquals(user, userService.login("siim", password));

        String tooLong = password + "x";
        assertEquals("Password must be at most 72 UTF-8 bytes", assertThrows(InvalidInputException.class,
                () -> userService.register("another", tooLong)).getMessage());
        assertEquals("Password must be at most 72 UTF-8 bytes", assertThrows(InvalidInputException.class,
                () -> userService.login("siim", tooLong)).getMessage());
        assertEquals(1, countUsers());
    }

    @Test
    void rejectsLoginForLegacyPasswordlessUser() throws Exception {
        userRepository.create("legacy", null);
        assertEquals("Invalid username or password", assertThrows(BusinessException.class,
                () -> userService.login("legacy", "password")).getMessage());
    }

    @Test
    void rejectsLoginForEmptyOrMalformedStoredHashes() throws Exception {
        userRepository.create("legacy", null);
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET password = ? WHERE username = ?")) {
            for (String hash : new String[]{"", " ", "malformed"}) {
                statement.setString(1, hash);
                statement.setString(2, "legacy");
                statement.executeUpdate();
                assertEquals("Invalid username or password", assertThrows(BusinessException.class,
                        () -> userService.login("legacy", "password")).getMessage());
            }
        }
    }

    @Test
    void validatesCredentialsBeforeRegistrationOrLogin() throws SQLException {
        for (String invalid : new String[]{null, "", " \t "}) {
            assertEquals("Username must not be blank", assertThrows(InvalidInputException.class,
                    () -> userService.register(invalid, "password")).getMessage());
            assertEquals("Password must not be blank", assertThrows(InvalidInputException.class,
                    () -> userService.register("siim", invalid)).getMessage());
            assertEquals("Username must not be blank", assertThrows(InvalidInputException.class,
                    () -> userService.login(invalid, "password")).getMessage());
            assertEquals("Password must not be blank", assertThrows(InvalidInputException.class,
                    () -> userService.login("siim", invalid)).getMessage());
        }
        assertEquals(0, countUsers());
    }

    @Test
    void validatesBeforeAccessingRepository() throws SQLException {
        connection.close();
        assertEquals("Username must not be blank", assertThrows(InvalidInputException.class,
                () -> userService.register(" ", "password")).getMessage());
        assertEquals("Password must not be blank", assertThrows(InvalidInputException.class,
                () -> userService.login("siim", " ")).getMessage());
    }

    private int countUsers() throws SQLException {
        try (Statement statement = connection.createStatement();
             var result = statement.executeQuery("SELECT COUNT(*) FROM users")) {
            if (!result.next()) {
                throw new SQLException("Count query returned no result");
            }
            return result.getInt(1);
        }
    }

    @Test
    void throwsUserNotFoundForMissingUser() {
        UserNotFoundException exception = assertThrows(
                UserNotFoundException.class,
                () -> userService.getUserById(999));

        assertEquals(
                "User with an id 999 was not found.",
                exception.getMessage());
    }
    @Test
    void rejectsPasswordlessAccountsWhenLookingUpRegisteredUsers() throws Exception {
        for (String hash : new String[]{null, "", "  "}) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM users");
            }
            User legacy = userRepository.create("legacy", hash);
            assertThrows(BusinessException.class, () -> userService.getRegisteredUser("legacy"));
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT id, password FROM users")) {
                assertTrue(result.next());
                assertEquals(legacy.id(), result.getInt("id"));
                assertEquals(hash, result.getString("password"));
                assertFalse(result.next());
            }
        }
    }

}
