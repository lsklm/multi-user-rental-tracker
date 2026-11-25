package exceptions;

public class CheckConstraintException extends RepositoryException {
    public CheckConstraintException(String message, Throwable cause, String error) {
        super(message, cause, error);
    }
}
