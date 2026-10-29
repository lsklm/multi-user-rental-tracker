package domain;

public record Rental (
        int rentalId,
        int itemId,
        int renterId,
        String startTime,
        String endTime,
        String returnedAt,
        RentalStatus status
) {}
