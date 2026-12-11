package exceptions;

public class NotNullConstraintException extends RepositoryException {
    public NotNullConstraintException(String message, Throwable cause, String error) {
        super(message, cause, error);
    }
}
