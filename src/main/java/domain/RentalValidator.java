package domain;

import exceptions.InvalidInputException;

public class RentalValidator {
    private RentalValidator() {
    }

    public static void validate(int itemId, int durationDays) throws InvalidInputException {
        if (itemId <= 0) {
            throw new InvalidInputException("Item id must be positive", "item_id.not_positive");
        }
        if (durationDays <= 0) {
            throw new InvalidInputException("Rental duration must be positive", "duration.not_positive");
        }
    }
}
