package exceptions;

public class MappingException extends RepositoryException {
    public MappingException(String message, String error) {
        super(message, error);
    }
    public MappingException(String message, Throwable cause, String error) {
            super(message, cause, error);
        }
}
