package exceptions;

public class BusinessException extends Exception {
    private String error;

    public BusinessException(String message
    ) {
        super(message);
    }

    public BusinessException(String message, String error) {
        super(message);
        this.error = error;
    }

    public String getError() {
        return error;
    }
}
