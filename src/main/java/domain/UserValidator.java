package domain;

import exceptions.InvalidInputException;

public class UserValidator {
    private UserValidator() {}

    public static void validateUsername(String username) throws InvalidInputException {
        if (username == null || username.isBlank()) {
            throw new InvalidInputException("Username must not be blank", "username.blank");
        }
    }
}
