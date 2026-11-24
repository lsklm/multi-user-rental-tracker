package exceptions;

public class IllegalActionException extends BusinessException {
    public IllegalActionException(String message) {
        super(message);
    }

    public IllegalActionException(String message, String error) {
        super(message, error);
    }
}
