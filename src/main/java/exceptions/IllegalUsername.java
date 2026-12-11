package exceptions;

public class IllegalUsername extends BusinessException {
    public IllegalUsername(String message, String error) {
        super(message, error);
    }
}
