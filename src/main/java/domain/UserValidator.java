package domain;

import java.nio.charset.StandardCharsets;

public final class UserValidator {
    private UserValidator() {}

    public static void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
    }

    public static void validateCredentials(String username, String password) {
        validateUsername(username);
        validatePassword(password);
    }

    public static void validatePassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password must not be blank");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be at most 72 UTF-8 bytes");
        }
    }
}
