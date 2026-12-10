package infrastructure;

import exceptions.InvalidInputException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashesPasswordsWithUniqueSalts() throws InvalidInputException {
        String firstHash = hasher.hash("correct horse battery staple");
        String secondHash = hasher.hash("correct horse battery staple");

        assertNotEquals("correct horse battery staple", firstHash);
        assertNotEquals(firstHash, secondHash);
        assertTrue(hasher.verify("correct horse battery staple", firstHash));
        assertTrue(hasher.verify("correct horse battery staple", secondHash));
    }

    @Test
    void rejectsWrongPassword() throws InvalidInputException {
        assertFalse(hasher.verify("wrong password", hasher.hash("correct password")));
    }

    @Test
    void rejectsMissingOrMalformedHashes() throws InvalidInputException {
        assertFalse(hasher.verify("password", null));
        assertFalse(hasher.verify("password", ""));
        assertFalse(hasher.verify("password", "  "));
        assertFalse(hasher.verify("password", "not a bcrypt hash"));
        assertFalse(hasher.verify("password", "$2a$"));
    }

    @Test
    void enforcesBcryptLimitInUtf8Bytes() throws InvalidInputException {
        for (String password : new String[]{"a".repeat(72), "\u00e9".repeat(36)}) {
            String hash = hasher.hash(password);
            assertTrue(hasher.verify(password, hash));
            assertThrows(InvalidInputException.class, () -> hasher.verify(password + "x", hash));
            assertThrows(InvalidInputException.class, () -> hasher.hash(password + "x"));
        }
    }
}
