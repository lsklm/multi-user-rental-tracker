package domain;

public record Item (
        int itemId,
        int ownerId,
        String itemName,
        String description,
        float costPerDay,
        String createdAt,
        ItemStatus status
) {
    @Override
    public String toString() {
        return "Item[item_id=" + itemId + ", owner_id=" + ownerId + ", item_name=" + itemName + ", description=" + description + ", cost_per_day=" + costPerDay +  ", createdAt=" + createdAt + ", status=" + status + "]";
    }
}
