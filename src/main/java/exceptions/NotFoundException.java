package exceptions;

public class NotFoundException extends RepositoryException{
    public NotFoundException(String message) {
        super(message);
    }
}
