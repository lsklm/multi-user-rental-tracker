package domain;

import exceptions.InvalidInputException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ValidatorTest {
    @FunctionalInterface
    interface InvalidOperation { void run() throws InvalidInputException; }

    private void rejects(String field, String code, InvalidOperation operation) {
        InvalidInputException error = assertThrows(InvalidInputException.class, operation::run);
        assertEquals(field, error.getField());
        assertEquals(code, error.getError());
        assertNotNull(error.getMessage());
    }

    @Test
    void itemValidationAcceptsFreeItemsAndRejectsBlankFieldsAndInvalidCosts() {
        assertDoesNotThrow(() -> ItemValidator.validate("Drill", "Cordless", 0));
        assertDoesNotThrow(() -> ItemValidator.validate("Drill", "Cordless", 5));
        for (String value : new String[]{null, "", " \t "}) {
            rejects("name", "name.blank", () -> ItemValidator.validateName(value));
            rejects("description", "description.blank", () -> ItemValidator.validateDescription(value));
        }
        for (float cost : new float[]{-1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            rejects("cost", "cost.negative_or_non_finite", () -> ItemValidator.validateCost(cost));
        }
    }

    @Test
    void rentalValidationReportsInvalidReferenceAndDurationFields() {
        assertDoesNotThrow(() -> RentalValidator.validate(1, 1));
        for (int value : new int[]{0, -1}) {
            rejects("item_id", "item_id.not_positive", () -> RentalValidator.validate(value, 1));
            rejects("duration", "duration.not_positive", () -> RentalValidator.validate(1, value));
        }
    }

    @Test
    void credentialsValidationReportsFieldsWithoutIncludingPasswordValues() {
        assertDoesNotThrow(() -> UserValidator.validateCredentials("liisa", "password"));
        assertDoesNotThrow(() -> UserValidator.validatePassword("é".repeat(36)));
        for (String value : new String[]{null, "", " \t "}) {
            rejects("username", "username.blank", () -> UserValidator.validateUsername(value));
            rejects("password", "password.blank", () -> UserValidator.validatePassword(value));
        }
        String secret = "é".repeat(37);
        InvalidInputException error = assertThrows(InvalidInputException.class,
                () -> UserValidator.validatePassword(secret));
        assertEquals("password", error.getField());
        assertEquals("password.max_length_exceeded", error.getError());
        assertFalse(error.getMessage().contains(secret));
    }
}
