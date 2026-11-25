package exceptions;

public class RepositoryException extends Exception {
    String error;

    public RepositoryException(String message) {
        super(message);
    }

    public RepositoryException(String message, Throwable cause) {
        super(message, cause);
    }

    public RepositoryException(String message, Throwable cause, String error) {
        super(message, cause);
        this.error = error;
    }

    public String getError() {
        return error;
    }
}
