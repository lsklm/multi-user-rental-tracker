package service;

import domain.User;
import infrastructure.SQLite;
import exceptions.RepositoryException;
import exceptions.UniqueConstraintException;
import exceptions.UserNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repository.UserRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void createsOwnerOnFirstUseAndReloadsItAfterRestart() throws RepositoryException, SQLException {
        assertTrue(userService.getOwner().isEmpty());
        User owner = userService.createOwner("liisa");

        assertEquals(new User(1, "liisa"), owner);
        userRepository.create("siim");

        db.close();
        db = new SQLite(databaseFile);
        connection = db.getConnection();
        userRepository = new UserRepository(connection);
        userService = new UserService(userRepository);

        assertEquals(Optional.of(owner), userService.getOwner());
        assertEquals(2, countUsers());
    }

    @Test
    void doesNotAllowCreatingASecondOwner() throws SQLException, RepositoryException {
        userRepository.create("liisa");

        assertThrows(IllegalStateException.class, () -> userService.createOwner("another"));
        assertEquals(1, countUsers());
    }

    @Test
    void getsOrCreatesRenterWithoutDuplicatingExistingUser() throws SQLException, RepositoryException {
        User created = userService.getOrCreateUser("siim");

        assertEquals(new User(1, "siim"), created);
        assertEquals(created, userService.getOrCreateUser("siim"));
        assertEquals(1, countUsers());
    }

    @Test
    void findsUserByIdAndUsernameAndReturnsEmptyForUnknownValues() throws RepositoryException {
        User created = userRepository.create("siim");

        assertEquals(Optional.of(created), userRepository.findById(created.id()));
        assertEquals(Optional.of(created), userRepository.findByUsername("siim"));
        assertTrue(userRepository.findById(999).isEmpty());
        assertTrue(userRepository.findByUsername("unknown").isEmpty());
    }

    @Test
    void reportsDuplicateUsernamesAsConstraintViolations() throws RepositoryException {
        userRepository.create("siim");

        assertThrows(
                UniqueConstraintException.class,
                () -> userRepository.create("siim"));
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
        assertTrue(assertThrows(RepositoryException.class, userRepository::findOwner)
                .getMessage().contains("find owner"));
        assertTrue(assertThrows(RepositoryException.class, () -> userRepository.create("liisa"))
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

        assertThrows(RepositoryException.class, () -> userRepository.create("ignored"));
    }

    @Test
    void rejectsBlankUsernamesBeforeWriting() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> userService.getOrCreateUser(" "));
        assertThrows(IllegalArgumentException.class, () -> userService.createOwner(null));
        assertEquals(0, countUsers());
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
}
