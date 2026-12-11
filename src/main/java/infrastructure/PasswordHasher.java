package infrastructure;

import domain.UserValidator;
import exceptions.InvalidInputException;
import org.mindrot.jbcrypt.BCrypt;

public class PasswordHasher {
    public String hash(String password) throws InvalidInputException {
        UserValidator.validatePassword(password);
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }

    public boolean verify(String password, String storedHash) throws InvalidInputException {
        if (storedHash == null || storedHash.isBlank()) {
            return false;
        }

        UserValidator.validatePassword(password);
        try {
            return BCrypt.checkpw(password, storedHash);
        } catch (IllegalArgumentException | IndexOutOfBoundsException exception) {
            return false;
        }
    }
}
