package exceptions;

public class MappingException extends RepositoryException {
    public MappingException(String message) {
        super(message);
    }
    public MappingException(String message, Throwable cause) {
            super(message, cause);
        }
}
