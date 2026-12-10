import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SeedSampleUsersTest {
    @Test
    void rejectsMissingOrExtraDatabaseArguments() {
        assertNotNull(new SeedSampleUsers());
        for (String[] args : new String[][]{ {}, {"one.db", "two.db"} }) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> SeedSampleUsers.main(args));
            assertEquals("Provide the database path", error.getMessage());
        }
    }

    @Test
    void rejectsPasswordSeedingWithoutAnInteractiveConsole() {
        assertNull(System.console(), "This test requires the normal non-interactive JUnit runner");
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> SeedSampleUsers.main(new String[]{"unused.db"}));
        assertEquals("An interactive console is required", error.getMessage());
    }
}
