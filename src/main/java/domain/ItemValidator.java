package domain;

import exceptions.InvalidInputException;

public class ItemValidator {
    private ItemValidator() {
    }

    public static void validateName(String name) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Item name must not be blank", "name.blank");
        }
    }
    public static void validateDescription(String description) throws InvalidInputException {
        if (description == null || description.isBlank()) {
            throw new InvalidInputException("Item description must not be blank", "description.blank");
        }
    }
    public static void validateCost(float costPerDay) throws InvalidInputException {
        if (!Float.isFinite(costPerDay) || costPerDay <= 0) {
            throw new InvalidInputException("Cost per day must be positive finite number", "cost.not_positive_finite_number");
        }
    }

    public static void validate(String name, String description, float costPerDay) throws InvalidInputException {
        validateName(name);
        validateDescription(description);
        validateCost(costPerDay);
    }
}
