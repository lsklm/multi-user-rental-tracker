package domain;

import exceptions.InvalidInputException;

public class ItemValidator {
    private ItemValidator() {
    }

    public static void validateName(String name) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Item name must not be blank", "name", "name.blank");
        }
    }
    public static void validateDescription(String description) throws InvalidInputException {
        if (description == null || description.isBlank()) {
            throw new InvalidInputException("Item description must not be blank", "description", "description.blank");
        }
    }
    public static void validateCost(float costPerDay) throws InvalidInputException {
        if (!Float.isFinite(costPerDay) || costPerDay < 0) {
            throw new InvalidInputException("Cost per day must be a finite number greater than or equal to zero", "cost", "cost.negative_or_non_finite");
        }
    }

    public static void validate(String name, String description, float costPerDay) throws InvalidInputException {
        validateName(name);
        validateDescription(description);
        validateCost(costPerDay);
    }

    public static void validateImportItem(Item item) throws InvalidInputException {
        validate(item.itemName(), item.description(), item.costPerDay());
        TimestampValidator.validate(item.createdAt());
        if (item.status() == null) {
            throw new InvalidInputException("Item status is required", "status", "status.invalid");
        }
    }
}
