package exceptions;

public class UserNotFoundException extends BusinessException {
    public UserNotFoundException(String message) {
        super(message);
    }

    public UserNotFoundException(String message, String error) {
        super(message, error);
    }
}
