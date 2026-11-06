package exceptions;

public class UniqueConstraintException extends RepositoryException {
    public UniqueConstraintException(String message, Throwable cause) {
        super(message, cause);
    }
}
