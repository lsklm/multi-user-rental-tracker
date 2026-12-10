package exceptions;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IllegalUsernameTest {
    @Test
    void preservesReadableMessageAndStructuredErrorCode() {
        BusinessException error = new IllegalUsername("Username is invalid", "username.invalid");
        assertEquals("Username is invalid", error.getMessage());
        assertEquals("username.invalid", error.getError());
    }
}
