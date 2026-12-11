package exceptions;

public class InvalidInputException extends BusinessException {
    private final String field;

    public InvalidInputException(String message, String field, String error) {
        super(message, error);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
