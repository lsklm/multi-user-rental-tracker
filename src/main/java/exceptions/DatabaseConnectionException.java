package exceptions;

public class DatabaseConnectionException extends RepositoryException {
    public DatabaseConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
