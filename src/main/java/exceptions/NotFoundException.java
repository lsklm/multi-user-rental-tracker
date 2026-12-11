package exceptions;

public class NotFoundException extends RepositoryException{
    public NotFoundException(String message, String error) {
        super(message, error);
    }
}
