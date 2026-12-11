package service;

import domain.User;
import domain.UserValidator;
import exceptions.InvalidInputException;
import exceptions.RepositoryException;
import infrastructure.PasswordHasher;
import repository.UserRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

public final class SampleUserSeeder {
    private static final List<String> SAMPLE_USERS = List.of("liisa", "meelis", "marili", "siim");

    private SampleUserSeeder() {}

    public static void seed(Connection connection, Function<String, char[]> passwordPrompt)
            throws SQLException, RepositoryException, InvalidInputException {
        if (!connection.getAutoCommit()) {
            throw new IllegalStateException("Seed operation requires an idle connection");
        }
        UserRepository users = new UserRepository(connection);
        PasswordHasher hasher = new PasswordHasher();
        connection.setAutoCommit(false);
        try {
            for (User user : users.findAll()) {
                if (user.password() == null || user.password().isBlank()) {
                    users.setPasswordHashForLegacyUser(user, promptHash(user.username(), passwordPrompt, hasher));
                }
            }
            for (String username : SAMPLE_USERS) {
                if (users.findByUsername(username).isEmpty()) {
                    users.create(username, promptHash(username, passwordPrompt, hasher));
                }
            }
            connection.commit();
        } catch (SQLException | RepositoryException | RuntimeException | InvalidInputException exception) {
            try {
                connection.rollback();
            } catch (SQLException rollbackError) {
                exception.addSuppressed(rollbackError);
                throw exception;
            }
            try {
                connection.setAutoCommit(true);
            } catch (SQLException restoreError) {
                exception.addSuppressed(restoreError);
            }
            throw exception;
        }
        connection.setAutoCommit(true);
    }

    private static String promptHash(String username, Function<String, char[]> passwordPrompt,
                                     PasswordHasher hasher) throws InvalidInputException {
        char[] input = passwordPrompt.apply(username);
        if (input == null) {
            throw new IllegalArgumentException("Password input was cancelled");
        }
        try {
            String password = new String(input);
            UserValidator.validateCredentials(username, password);
            return hasher.hash(password);
        } finally {
            Arrays.fill(input, '\0');
        }
    }
}
