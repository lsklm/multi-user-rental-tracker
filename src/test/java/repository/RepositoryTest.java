package repository;

import domain.Item;
import domain.ItemStatus;
import exceptions.RepositoryException;
import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.UserService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class RepositoryTest {
    private SQLite db;
    private Path databaseFile;
    private Connection connection;
    private UserRepository userRepository;
    private ItemRepository itemRepository;

    @BeforeEach
    void setUp() throws Exception {
        databaseFile = Files.createTempFile("rental-tracker-test-", ".db");
        db = new SQLite(databaseFile);
        connection = db.getConnection();

        userRepository = new UserRepository(connection);
        itemRepository = new ItemRepository(connection);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
        if (databaseFile != null) {
            Files.deleteIfExists(databaseFile);
        }
    }

    @Test
    void findsOnlyRequestedOwnersItemsAcrossAllStatuses() throws RepositoryException, SQLException {
        userRepository.create("mai");
        userRepository.create("juuli");

        Item hammer = itemRepository.create(1, "Hammer", "wooden", 1.44F, ItemStatus.AVAILABLE);
        Item ladder = itemRepository.create(1, "Ladder", "wooden", 2.79F, ItemStatus.RENTED);
        Item drill = itemRepository.create(1, "Drill", "electric", 9.21F, ItemStatus.UNLISTED);
        Item saw = itemRepository.create(2, "Saw", "tiny", 0.4F, ItemStatus.AVAILABLE);

        List<Item> items = itemRepository.findByOwner(1);

        assertEquals(List.of(hammer, ladder, drill), items);

        try (Statement statement = connection.createStatement()) {
            try (ResultSet result = statement.executeQuery("""
                    SELECT *
                    FROM listed_items
                    WHERE owner_id = 1
                    ORDER BY item_id
                    """)) {
                assertTrue(result.next());
                assertEquals("Hammer", result.getString("item_name"));
                assertTrue(result.next());
                assertEquals("Ladder", result.getString("item_name"));
                assertTrue(result.next());
                assertEquals("Drill", result.getString("item_name"));
                assertFalse(result.next());
            }
        }
    }
}
