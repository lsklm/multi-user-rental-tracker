package exceptions;

public class RepositoryException extends Exception {
    String error;

    public RepositoryException(String message, String error) {
        super(message);
        this.error = error;
    }

    public RepositoryException(String message, Throwable cause, String error) {
        super(message, cause);
        this.error = error;
    }

    public String getError() {
        return error;
    }
}
