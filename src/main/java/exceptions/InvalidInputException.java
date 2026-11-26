package exceptions;

public class InvalidInputException extends BusinessException {
    public InvalidInputException(String message, String error) {
        super(message, error);
    }
}
