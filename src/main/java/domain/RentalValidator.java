package domain;

import exceptions.InvalidInputException;

import java.time.LocalDateTime;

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

    public static void validateImportRental(Rental rental) throws InvalidInputException {
        LocalDateTime startTime = TimestampValidator.validateRentalTimestamp(rental.startTime(), false);
        LocalDateTime endTime = TimestampValidator.validateRentalTimestamp(rental.endTime(), false);

        if (rental.status() == null) {
            throw new InvalidInputException("Rental status is required", "status", "status.invalid");
        }

        LocalDateTime returnedAt = TimestampValidator.validateRentalTimestamp(rental.returnedAt(), rental.status() == RentalStatus.ACTIVE);
        if (rental.status() == RentalStatus.ACTIVE && rental.returnedAt() != null) {
            throw new InvalidInputException("Active rental cannot have a return timestamp", "returned_at", "rental.unexpected_return");
        }

        if (!startTime.isBefore(endTime)) {
            throw new InvalidInputException("End time must be after start time", "end_time", "end_time.not_after_start_time");
        }

        if (returnedAt != null && returnedAt.isBefore(startTime)) {
            throw new InvalidInputException("Return timestamp cannot be before start time", "returned_at", "returned_at.before_start_time");
        }
    }
}
