package domain;

public final class UserValidator {
    private UserValidator() {}

    public static void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
    }

    public static void validateCredentials(String username, String password) {
        validateUsername(username);
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password must not be blank");
        }
    }
}
