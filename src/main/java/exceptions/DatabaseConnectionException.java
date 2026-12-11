package exceptions;

public class DatabaseConnectionException extends RepositoryException {
    public DatabaseConnectionException(String message, Throwable cause, String error) {
        super(message, cause, error);
    }
}
