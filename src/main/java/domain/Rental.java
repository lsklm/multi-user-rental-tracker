package domain;

public record Rental (
        int rentalId,
        int itemId,
        int renterId,
        String startTime,
        String endTime,
        String returnedAt,
        RentalStatus status
) {
    @Override
    public String toString() {
        return "Rental[rental_id=" + rentalId + ", item_id=" + itemId + ", renter_id=" + renterId + ", start_time=" + startTime + ", end_time=" + endTime +  ", returned_at=" + returnedAt + ", status=" + status + "]";
    }
}
