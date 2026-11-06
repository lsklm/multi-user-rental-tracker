package exceptions;

public class NotNullConstraintException extends RepositoryException {
    public NotNullConstraintException(String message, Throwable cause) {
        super(message, cause);
    }
}
