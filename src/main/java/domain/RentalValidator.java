package domain;

import exceptions.InvalidInputException;

public class RentalValidator {
    private RentalValidator() {
    }

    public static void validateDuration(int duration) throws InvalidInputException {
        if (duration <= 0) {
            throw new InvalidInputException("Rental duration must be positive", "duration", "duration.not_positive");
        }
    }

    public static void validate(int itemId, int duration) throws InvalidInputException {
        if (itemId <= 0) {
            throw new InvalidInputException("Item id must be positive", "item_id", "item_id.not_positive");
        }
        validateDuration(duration);
    }
}
