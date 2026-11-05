package service;

import domain.Item;
import domain.ItemStatus;
import domain.Rental;
import exceptions.IllegalActionException;
import exceptions.RepositoryException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemServiceTest {
    @TempDir
    Path directory;

    private Connection connection;
    private ItemRepository itemRepository;
    private UserService userService;
    private ItemService itemService;
    private RentalService rentalService;

    @BeforeEach
    void setUp() throws Exception {
        connection = DriverManager.getConnection("jdbc:sqlite:" + directory.resolve("items.db"));
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("""
                    CREATE TABLE users (
                        id INTEGER PRIMARY KEY,
                        username TEXT NOT NULL UNIQUE,
                        password TEXT,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            statement.execute("""
                    CREATE TABLE listed_items (
                        item_id INTEGER PRIMARY KEY,
                        owner_id INTEGER NOT NULL REFERENCES users(id),
                        item_name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        cost_per_day REAL NOT NULL CHECK (cost_per_day >= 0),
                        status TEXT NOT NULL CHECK (status IN ('available', 'rented', 'unlisted')),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            statement.execute("""
                    CREATE TABLE rentals (
                        rental_id INTEGER PRIMARY KEY,
                        item_id INTEGER NOT NULL REFERENCES listed_items(item_id),
                        renter_id INTEGER NOT NULL REFERENCES users(id),
                        start_time TEXT NOT NULL,
                        end_time TEXT NOT NULL,
                        returned_at TEXT,
                        status TEXT NOT NULL CHECK (status IN ('active', 'closed'))
                    )
                    """);
        }
        itemRepository = new ItemRepository(connection);
        userService = new UserService(new UserRepository(connection));
        itemService = new ItemService(itemRepository, userService);
        rentalService = new RentalService(itemRepository, new RentalRepository(connection), userService);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    void createsAvailableListingWithDatabaseTimestampAndOwner() throws Exception {
        int ownerId = userService.createOwner("owner").id();

        Item item = itemService.createItem("Builder's ladder", "Six steps", 5.5f);

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM listed_items WHERE item_id = ?")) {
            statement.setInt(1, item.itemId());
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(ownerId, result.getInt("owner_id"));
                assertEquals("Builder's ladder", result.getString("item_name"));
                assertEquals("Six steps", result.getString("description"));
                assertEquals(5.5f, result.getFloat("cost_per_day"));
                assertEquals("available", result.getString("status"));
                assertTrue(!result.getString("created_at").isBlank());
                assertEquals(result.getString("created_at"), item.createdAt());
            }
        }
        assertEquals(item, itemService.getItemById(item.itemId()));
    }

    @Test
    void includesAllStatusesInInventoryAndFiltersAvailableAndRentedItems() throws Exception {
        int ownerId = userService.createOwner("owner").id();
        Item available = itemRepository.create(ownerId, "Ladder", "Steps", 5, ItemStatus.AVAILABLE);
        Item drill = itemRepository.create(ownerId, "Drill", "Cordless", 4, ItemStatus.AVAILABLE);
        rentalService.recordRental(drill.itemId(), "renter", 1);
        Item rented = itemService.getItemById(drill.itemId());
        Item unlisted = itemRepository.create(ownerId, "Tent", "Camping", 8, ItemStatus.UNLISTED);
        int otherOwner = userService.getOrCreateUser("other").id();
        itemRepository.create(otherOwner, "Other ladder", "Steps", 1, ItemStatus.AVAILABLE);
        itemRepository.create(otherOwner, "Other drill", "Cordless", 1, ItemStatus.RENTED);

        assertEquals(List.of(available, rented, unlisted), itemService.getInventory());
        assertEquals(List.of(available), itemService.getAvailableItems());
        assertEquals(List.of(rented), itemService.getRentedItems());
        assertEquals(5, countItems());
    }

    @Test
    void listsAllItemsWhenInventoryExceedsOnePage() throws Exception {
        int ownerId = userService.createOwner("owner").id();
        for (int i = 0; i < 6; i++) {
            itemRepository.create(ownerId, "Item " + i, "Description", 0, ItemStatus.AVAILABLE);
        }

        assertEquals(6, itemService.getInventory().size());
        assertEquals(6, countItems());
    }

    @Test
    void returnsEmptyListsForAnOwnerWithNoItems() throws Exception {
        userService.createOwner("owner");

        assertTrue(itemService.getInventory().isEmpty());
        assertTrue(itemService.getAvailableItems().isEmpty());
        assertTrue(itemService.getRentedItems().isEmpty());
    }

    @Test
    void delistsAndRelistsAvailableItemWithoutDeletingIt() throws Exception {
        userService.createOwner("owner");
        Item item = itemService.createItem("Ladder", "Steps", 5);

        assertEquals(ItemStatus.UNLISTED, itemService.delistItem(item.itemId()).status());
        assertEquals("unlisted", persistedStatus(item.itemId()));
        assertTrue(itemService.getAvailableItems().isEmpty());
        assertEquals(1, itemService.getInventory().size());
        assertEquals(ItemStatus.AVAILABLE, itemService.relistItem(item.itemId()).status());
        assertEquals("available", persistedStatus(item.itemId()));
        assertEquals(1, countItems());
    }

    @Test
    void blocksRelistingUntilDelistedRentalIsReturnedAndPreservesHistory() throws Exception {
        userService.createOwner("owner");
        Item item = itemService.createItem("Ladder", "Steps", 5);
        Rental rental = rentalService.recordRental(item.itemId(), "renter", 2);

        itemService.delistItem(item.itemId());

        assertEquals("unlisted", persistedStatus(item.itemId()));
        assertEquals(List.of(item.itemId()),
                itemService.getRentedItems().stream().map(Item::itemId).toList());
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("unlisted", persistedStatus(item.itemId()));
        assertThrows(IllegalActionException.class,
                () -> rentalService.recordRental(item.itemId(), "another", 1));

        rentalService.confirmReturn(rental.rentalId());
        assertEquals("unlisted", persistedStatus(item.itemId()));
        assertTrue(itemService.getRentedItems().isEmpty());
        itemService.relistItem(item.itemId());
        assertEquals("available", persistedStatus(item.itemId()));
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT status, returned_at FROM rentals")) {
            assertTrue(result.next());
            assertEquals("closed", result.getString("status"));
            assertTrue(!result.getString("returned_at").isBlank());
        }
    }

    @Test
    void rejectsInvalidTransitionsWithoutChangingStatus() throws Exception {
        userService.createOwner("owner");
        Item item = itemService.createItem("Ladder", "Steps", 5);
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("available", persistedStatus(item.itemId()));
        rentalService.recordRental(item.itemId(), "renter", 1);
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("rented", persistedStatus(item.itemId()));
        itemService.delistItem(item.itemId());
        assertThrows(IllegalActionException.class, () -> itemService.delistItem(item.itemId()));
        assertEquals("unlisted", persistedStatus(item.itemId()));
    }

    @Test
    void rejectsMissingAndForeignItemsForLookupAndStatusChanges() throws Exception {
        userService.createOwner("owner");
        int other = userService.getOrCreateUser("other").id();
        Item foreign = itemRepository.create(other, "Tent", "Camping", 5, ItemStatus.AVAILABLE);

        for (int id : new int[]{999, foreign.itemId()}) {
            assertThrows(IllegalActionException.class, () -> itemService.getItemById(id));
            assertThrows(IllegalActionException.class, () -> itemService.delistItem(id));
            assertThrows(IllegalActionException.class, () -> itemService.relistItem(id));
        }
        assertEquals("available", persistedStatus(foreign.itemId()));
    }

    @Test
    void requiresAnOwnerForAllOperations() throws Exception {
        assertThrows(IllegalActionException.class, () -> itemService.createItem("Ladder", "Steps", 5));
        assertThrows(IllegalActionException.class, itemService::getInventory);
        assertThrows(IllegalActionException.class, itemService::getAvailableItems);
        assertThrows(IllegalActionException.class, itemService::getRentedItems);
        assertThrows(IllegalActionException.class, () -> itemService.getItemById(1));
        assertThrows(IllegalActionException.class, () -> itemService.delistItem(1));
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(1));
        assertEquals(0, countItems());
    }

    @Test
    void rejectsInvalidFieldsBeforeWriting() throws Exception {
        userService.createOwner("owner");
        for (String invalid : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> itemService.createItem(invalid, "Steps", 1));
            assertThrows(IllegalArgumentException.class, () -> itemService.createItem("Ladder", invalid, 1));
        }
        for (float invalid : new float[]{-1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> itemService.createItem("Ladder", "Steps", invalid));
        }
        assertEquals(0, countItems());
    }

    @Test
    void rejectsStaleStatusUpdatesAndActiveRentalRelistingAtRepositoryBoundary() throws Exception {
        userService.createOwner("owner");
        Item item = itemService.createItem("Ladder", "Steps", 5);
        assertThrows(RepositoryException.class,
                () -> itemRepository.updateStatus(item.itemId(), ItemStatus.RENTED, ItemStatus.UNLISTED));
        assertEquals("available", persistedStatus(item.itemId()));

        rentalService.recordRental(item.itemId(), "renter", 1);
        itemService.delistItem(item.itemId());
        assertThrows(RepositoryException.class,
                () -> itemRepository.updateStatus(item.itemId(), ItemStatus.UNLISTED, ItemStatus.AVAILABLE));
        assertEquals("unlisted", persistedStatus(item.itemId()));
    }

    @Test
    void surfacesDatabaseFailuresInsteadOfReturningSuccess() throws Exception {
        userService.createOwner("owner");
        Item item = itemService.createItem("Ladder", "Steps", 5);
        itemService.delistItem(item.itemId());
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE rentals");
        }
        assertThrows(RepositoryException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("unlisted", persistedStatus(item.itemId()));
        connection.close();
        assertThrows(RepositoryException.class,
                () -> itemRepository.create(1, "Ladder", "Steps", 5, ItemStatus.AVAILABLE));
        assertThrows(RepositoryException.class,
                () -> itemRepository.updateStatus(item.itemId(), ItemStatus.UNLISTED, ItemStatus.AVAILABLE));
    }

    private int countItems() throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM listed_items")) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

    private String persistedStatus(int itemId) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT status FROM listed_items WHERE item_id = ?")) {
            statement.setInt(1, itemId);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getString("status");
            }
        }
    }
}
