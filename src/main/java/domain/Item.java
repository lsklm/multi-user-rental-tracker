package domain;

public record Item (
        int itemId,
        int ownerId,
        String itemName,
        String description,
        float costPerDay,
        String createdAt,
        ItemStatus status
) {}
