package exceptions;

public class AmbiguousMatchException extends RepositoryException {
    public AmbiguousMatchException(String message, String error) {
        super(message, error);
    }
}
