package exceptions;

public class CheckConstraintException extends RepositoryException {
    public CheckConstraintException(String message, Throwable cause) {
        super(message, cause);
    }
}
