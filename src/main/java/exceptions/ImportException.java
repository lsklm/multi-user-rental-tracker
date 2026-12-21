package exceptions;

public class ImportException extends BusinessException {
    public ImportException(String message, String error) {
        super(message, error);
    }
}
