package exceptions;

public class ForeignKeyConstraintException extends RepositoryException {
    public ForeignKeyConstraintException(String message, Throwable cause, String error) {
        super(message, cause, error);
    }
}
