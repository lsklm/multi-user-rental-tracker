package domain;

import exceptions.InvalidInputException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class TimestampValidator {
    private TimestampValidator() {}

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter RENTAL_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

    public static void validate(String timestamp) throws InvalidInputException {
        if (timestamp == null || timestamp.isBlank()) {
            throw new InvalidInputException("Timestamp is required", "timestamp", "timestamp.blank");
        }
        try {
            LocalDateTime.parse(timestamp, FORMATTER);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("Invalid timestamp format", "timestamp", "timestamp.invalid");
        }
    }

    public static LocalDateTime validateRentalTimestamp(String timestamp, boolean nullAllowed) throws InvalidInputException {
        if (timestamp == null || timestamp.isBlank()) {
            if (nullAllowed) {
                return null;
            }
            throw new InvalidInputException("Timestamp is required", "timestamp", "timestamp.blank");
        }
        try {
            return LocalDateTime.parse(timestamp, RENTAL_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("Invalid timestamp format", "timestamp", "timestamp.invalid");
        }
    }
}
