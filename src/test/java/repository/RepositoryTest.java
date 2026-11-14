package repository;

import domain.Item;
import domain.ItemStatus;
import domain.Rental;
import domain.RentalStatus;
import exceptions.RepositoryException;
import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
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
    private RentalRepository rentalRepository;

    @BeforeEach
    void setUp() throws Exception {
        databaseFile = Files.createTempFile("rental-tracker-test-", ".db");
        db = new SQLite(databaseFile);
        connection = db.getConnection();

        userRepository = new UserRepository(connection);
        itemRepository = new ItemRepository(connection);
        rentalRepository = new RentalRepository(connection);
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

    @Test
    void findsOnlyAvailableItemsForRequestedOwner() throws RepositoryException, SQLException {
        int ownerId = userRepository.create("mai").id();
        int otherOwnerId = userRepository.create("juuli").id();

        Item hammer = itemRepository.create(ownerId, "Hammer", "wooden", 1.44F, ItemStatus.AVAILABLE);
        Item ladder = itemRepository.create(ownerId, "Ladder", "wooden", 2.79F, ItemStatus.AVAILABLE);
        createRental(ladder.itemId(), otherOwnerId, null, RentalStatus.ACTIVE);
        itemRepository.create(ownerId, "Drill", "electric", 9.21F, ItemStatus.UNLISTED);
        itemRepository.create(otherOwnerId, "Saw", "tiny", 0.4F, ItemStatus.AVAILABLE);

        List<Item> items = itemRepository.findAvailableByOwner(ownerId);

        assertEquals(List.of(hammer), items);

        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT item_name
                FROM listed_items
                WHERE owner_id = ? AND LOWER(status) = 'available'
                ORDER BY item_id
                """)) {
            statement.setInt(1, ownerId);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("Hammer", result.getString("item_name"));
                assertFalse(result.next());
            }
        }
    }

    @Test
    void findsOnlyItemsWithActiveRentalsForRequestedOwner() throws RepositoryException, SQLException {
        int ownerId = userRepository.create("mai").id();
        int otherOwnerId = userRepository.create("juuli").id();

        Item activeRental = itemRepository.create(ownerId, "Hammer", "wooden", 1.44F, ItemStatus.AVAILABLE);
        createRental(activeRental.itemId(), otherOwnerId, null, RentalStatus.ACTIVE);
        Item closedRental = itemRepository.create(ownerId, "Ladder", "wooden", 2.79F, ItemStatus.AVAILABLE);
        createRental(closedRental.itemId(), otherOwnerId, "2026-11-02 09:00", RentalStatus.CLOSED);
        Item otherOwnersRental = itemRepository.create(
                otherOwnerId, "Saw", "tiny", 0.4F, ItemStatus.AVAILABLE);
        createRental(otherOwnersRental.itemId(), ownerId, null, RentalStatus.ACTIVE);

        List<Item> items = itemRepository.findRentedByOwner(ownerId);

        assertEquals(List.of(itemRepository.findById(activeRental.itemId()).orElseThrow()), items);

        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT i.item_name
                FROM listed_items i
                JOIN rentals r ON r.item_id = i.item_id
                WHERE i.owner_id = ? AND LOWER(r.status) = 'active'
                ORDER BY i.item_id
                """)) {
            statement.setInt(1, ownerId);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("Hammer", result.getString("item_name"));
                assertFalse(result.next());
            }
        }
    }

    private void createRental(
            int itemId, int renterId, String returnedAt, RentalStatus status) throws RepositoryException {
        rentalRepository.createAndRentItem(
                new Rental(0, itemId, renterId,
                        "2026-11-01 09:00", "2026-11-03 09:00", returnedAt, status),
                ItemStatus.RENTED);
    }
}
