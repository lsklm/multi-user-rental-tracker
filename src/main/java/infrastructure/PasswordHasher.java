package infrastructure;

import org.mindrot.jbcrypt.BCrypt;

import java.util.Objects;

public class PasswordHasher {
    public String hash(String password) {
        return BCrypt.hashpw(Objects.requireNonNull(password, "password"), BCrypt.gensalt());
    }

    public boolean verify(String password, String storedHash) {
        if (storedHash == null || storedHash.isBlank()) {
            return false;
        }

        Objects.requireNonNull(password, "password");
        try {
            return BCrypt.checkpw(password, storedHash);
        } catch (IllegalArgumentException | IndexOutOfBoundsException exception) {
            return false;
        }
    }
}
