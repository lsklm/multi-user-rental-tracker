package exceptions;

public class UniqueConstraintException extends RepositoryException {
    public UniqueConstraintException(String message, Throwable cause, String error) {
        super(message, cause, error);
    }
}
