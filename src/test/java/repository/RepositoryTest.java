package repository;

import domain.*;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.UserService;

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
    private UserService userService;

    @BeforeEach
    void setUp() throws Exception {
        databaseFile = Files.createTempFile("rental-tracker-test-", ".db");
        db = new SQLite(databaseFile);
        connection = db.getConnection();

        userRepository = new UserRepository(connection);
        itemRepository = new ItemRepository(connection);
        rentalRepository = new RentalRepository(connection);
        userService = new UserService(userRepository);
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
        userRepository.create("mai", null);
        userRepository.create("juuli", null);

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
    void findsOnlyRequestedOwnersActiveRentalsInDueDateOrder() throws RepositoryException, SQLException, BusinessException, InfrastructureException {
        User mai = userRepository.create("mai", null);
        User juuli = userService.register("juuli", "password");
        userService.login("juuli", "password");

        Item hammer = itemRepository.create(juuli.id(), "Hammer", "wooden", 1.44F, ItemStatus.AVAILABLE);
        Item ladder = itemRepository.create(juuli.id(), "Ladder", "wooden", 2.79F, ItemStatus.RENTED);
        Item drill = itemRepository.create(mai.id(), "Drill", "electric", 9.21F, ItemStatus.UNLISTED);
        Item saw = itemRepository.create(mai.id(), "Saw", "tiny", 0.4F, ItemStatus.AVAILABLE);

        Rental hammerRental = rentalRepository.createAndRentItem(new Rental(0, hammer.itemId(), juuli.id(), "2026-11-16 12:30", "2026-11-19 12:30", null, RentalStatus.ACTIVE), ItemStatus.RENTED);
        Rental ladderRental = rentalRepository.createAndRentItem(new Rental(0, ladder.itemId(), juuli.id(), "2026-11-16 12:30", "2026-11-16 12:30", null, RentalStatus.ACTIVE), ItemStatus.RENTED);
        rentalRepository.createAndRentItem(new Rental(0, drill.itemId(), mai.id(), "2026-11-16 12:30", "2026-11-17 12:30", "2026-11-17 12:00", RentalStatus.CLOSED), drill.status());
        rentalRepository.createAndRentItem(new Rental(0, saw.itemId(), mai.id(), "2026-11-16 12:30", "2026-11-18 12:30", null, RentalStatus.ACTIVE), ItemStatus.RENTED);

        List<Rental> rentals = rentalRepository.findActiveByOwner(juuli.id());

        assertEquals(List.of(ladderRental, hammerRental), rentals);

        try (PreparedStatement statement = connection.prepareStatement(
                """
                    SELECT r.rental_id
                    FROM rentals r
                    JOIN listed_items i ON i.item_id = r.item_id
                    WHERE i.owner_id = ? AND r.status = 'active'
                    ORDER BY r.end_time, r.rental_id
                    """
        )) {
            statement.setInt(1, juuli.id());
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(ladderRental.rentalId(), result.getInt("rental_id"));
                assertTrue(result.next());
                assertEquals(hammerRental.rentalId(), result.getInt("rental_id"));
                assertFalse(result.next());
            }
        }
    }

    @Test
    void findsOnlyAvailableItemsForRequestedOwner() throws RepositoryException, SQLException {
        int ownerId = userRepository.create("mai", null).id();
        int otherOwnerId = userRepository.create("juuli", null).id();

        itemRepository.create(ownerId, "Hammer", "wooden", 1.44F, ItemStatus.AVAILABLE);
        Item ladder = itemRepository.create(otherOwnerId, "Ladder", "wooden", 2.79F, ItemStatus.AVAILABLE);
        createRental(ladder.itemId(), ownerId, null, RentalStatus.ACTIVE);
        itemRepository.create(otherOwnerId, "Drill", "electric", 9.21F, ItemStatus.UNLISTED);
        Item saw = itemRepository.create(otherOwnerId, "Saw", "tiny", 0.4F, ItemStatus.AVAILABLE);

        List<Item> items = itemRepository.findAvailableExcludingOwner(ownerId);

        assertEquals(List.of(saw), items);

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
        int ownerId = userRepository.create("mai", null).id();
        int otherOwnerId = userRepository.create("juuli", null).id();

        Item activeRental = itemRepository.create(ownerId, "Hammer", "wooden", 1.44F, ItemStatus.AVAILABLE);
        createRental(activeRental.itemId(), otherOwnerId, null, RentalStatus.ACTIVE);
        Item closedRental = itemRepository.create(ownerId, "Ladder", "wooden", 2.79F, ItemStatus.AVAILABLE);
        createRental(closedRental.itemId(), otherOwnerId, "2026-11-02 09:00", RentalStatus.CLOSED);
        Item otherOwnersRental = itemRepository.create(otherOwnerId, "Saw", "tiny", 0.4F, ItemStatus.AVAILABLE);
        createRental(otherOwnersRental.itemId(), ownerId, null, RentalStatus.ACTIVE);
        Item tent = itemRepository.create(ownerId, "Tent", "camping", 5F, ItemStatus.AVAILABLE);
        createRental(tent.itemId(), otherOwnerId, null, RentalStatus.ACTIVE);
        itemRepository.updateStatus((tent.itemId()), ItemStatus.RENTED, ItemStatus.UNLISTED);

        List<Item> items = itemRepository.findRentedByCurrentUser(ownerId);

        assertEquals(List.of(
                itemRepository.findById(otherOwnersRental.itemId()).orElseThrow()
                ), items);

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
                assertTrue(result.next());
                assertEquals("Tent", result.getString("item_name"));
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
