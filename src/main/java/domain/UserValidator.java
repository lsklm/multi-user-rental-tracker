package domain;

import exceptions.InvalidInputException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class UserValidator {
    private UserValidator() {}

    public static void validateUsername(String username) throws InvalidInputException {
        if (username == null || username.isBlank()) {
            throw new InvalidInputException("Username must not be blank", "username", "username.blank");
        }
    }

    public static void validateCredentials(String username, String password) throws InvalidInputException {
        validateUsername(username);
        validatePassword(password);
    }

    public static void validatePassword(String password) throws InvalidInputException {
        if (password == null || password.isBlank()) {
            throw new InvalidInputException("Password must not be blank", "password", "password.blank");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidInputException("Password must be at most 72 UTF-8 bytes", "password", "password.max_length_exceeded");
        }
    }
}
