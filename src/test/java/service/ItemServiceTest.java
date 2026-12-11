package service;

import domain.Item;
import domain.ItemStatus;
import domain.Rental;
import domain.RentalStatus;
import domain.User;
import exceptions.*;
import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;

import java.nio.file.Path;
import java.sql.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ItemServiceTest {
    private SQLite db;
    private UserRepository userRepository;

    @TempDir
    Path directory;

    private Connection connection;
    private ItemRepository itemRepository;
    private RentalRepository rentalRepository;
    private ItemService itemService;
    private RentalService rentalService;
    private UserService userService;

    @BeforeEach
    void setUp() throws Exception {
        db = new SQLite(directory.resolve("items.db"));
        connection = db.getConnection();

        userRepository = new UserRepository(connection);
        itemRepository = new ItemRepository(connection);
        rentalRepository = new RentalRepository(connection);

        userService = new UserService(userRepository);
        itemService = new ItemService(itemRepository, userService);
        rentalService = new RentalService(itemRepository, rentalRepository, userService, itemService);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
    }

    @Test
    void createsAvailableListingWithDatabaseTimestampAndOwner() throws Exception {
        int ownerId = createOwner().id();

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
                assertFalse(result.getString("created_at").isBlank());
                assertEquals(result.getString("created_at"), item.createdAt());
            }
        }
        assertEquals(item, itemService.getOwnedItemById(item.itemId()));
    }

    @Test
    void allowsSeparateItemsWithTheSameName() throws Exception {
        int ownerId = createOwner().id();
        Item existing = itemRepository.create(
                ownerId, "Ladder", "6-step aluminium ladder", 5, ItemStatus.AVAILABLE);

        Item added = itemService.createItem("Ladder", "ladder", 10);

        assertNotEquals(existing.itemId(), added.itemId());
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT item_id, description, cost_per_day, status FROM listed_items "
                        + "WHERE owner_id = ? AND item_name = ? ORDER BY item_id")) {
            statement.setInt(1, ownerId);
            statement.setString(2, "Ladder");
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(existing.itemId(), result.getInt("item_id"));
                assertEquals("6-step aluminium ladder", result.getString("description"));
                assertEquals(5, result.getFloat("cost_per_day"));
                assertEquals("available", result.getString("status"));
                assertTrue(result.next());
                assertEquals(added.itemId(), result.getInt("item_id"));
                assertEquals("ladder", result.getString("description"));
                assertEquals(10, result.getFloat("cost_per_day"));
                assertEquals("available", result.getString("status"));
                assertFalse(result.next());
            }
        }
    }

    @Test
    void includesAllStatusesInInventoryAndFiltersAvailableAndRentedItems() throws Exception {
        int ownerId = createOwner().id();
        int otherOwner = userService.register("other", "password").id();
        Item available = itemRepository.create(ownerId, "Ladder", "Steps", 5, ItemStatus.AVAILABLE);
        Item drill = itemRepository.create(ownerId, "Drill", "Cordless", 4, ItemStatus.AVAILABLE);
        userService.login("other", "password");
        createActiveRental(drill.itemId());
        Item rented = itemRepository.findById(drill.itemId()).orElseThrow();
        Item unlisted = itemRepository.create(ownerId, "Tent", "Camping", 8, ItemStatus.UNLISTED);
        Item otherAvailable = itemRepository.create(otherOwner, "Other ladder", "Steps", 1, ItemStatus.AVAILABLE);
        itemRepository.create(otherOwner, "Other drill", "Cordless", 1, ItemStatus.RENTED);

        userService.login("owner", "password");

        assertEquals(List.of(available, rented, unlisted), itemService.getInventory());
        assertEquals(List.of(otherAvailable), itemService.getAvailableItems());
        userService.login("renter", "password");
        assertEquals(List.of(rented), itemService.getRentedItems());
        assertEquals(5, countItems());
    }

    @Test
    void listsAllItemsWhenInventoryExceedsOnePage() throws Exception {
        int ownerId = createOwner().id();
        for (int i = 0; i < 6; i++) {
            itemRepository.create(ownerId, "Item " + i, "Description", 1, ItemStatus.AVAILABLE);
        }

        assertEquals(6, itemService.getInventory().size());
        assertEquals(6, countItems());
    }

    @Test
    void returnsEmptyListsForAnOwnerWithNoItems() throws Exception {
        createOwner();

        assertTrue(itemService.getInventory().isEmpty());
        assertTrue(itemService.getAvailableItems().isEmpty());
        assertTrue(itemService.getRentedItems().isEmpty());
    }

    @Test
    void delistsAndRelistsAvailableItemWithoutDeletingIt() throws Exception {
        User owner = createOwner();
        Item item = itemRepository.create(
                owner.id(), "Ladder", "Steps", 5, ItemStatus.AVAILABLE);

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
        User owner = createOwner();

        Item item = itemRepository.create(
                owner.id(), "Ladder", "Steps", 5, ItemStatus.AVAILABLE);
        Rental rental = createActiveRental(item.itemId());

        itemService.delistItem(item.itemId());

        assertEquals("unlisted", persistedStatus(item.itemId()));

        userService.login("renter", "password");
        assertEquals(List.of(item.itemId()),
                itemService.getRentedItems().stream().map(Item::itemId).toList());

        userService.login("owner", "password");
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("unlisted", persistedStatus(item.itemId()));

        userService.login("renter", "password");
        assertThrows(IllegalActionException.class,
                () -> rentalService.recordRental(item.itemId(), 1));

        userService.login("owner", "password");
        rentalService.confirmReturn(rental.rentalId());
        assertEquals("unlisted", persistedStatus(item.itemId()));
        assertTrue(itemService.getRentedItems().isEmpty());

        userService.login("owner", "password");
        itemService.relistItem(item.itemId());
        assertEquals("available", persistedStatus(item.itemId()));
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT status, returned_at FROM rentals")) {
            assertTrue(result.next());
            assertEquals("closed", result.getString("status"));
            assertFalse(result.getString("returned_at").isBlank());
        }
    }

    @Test
    void rejectsInvalidTransitionsWithoutChangingStatus() throws Exception {
        User owner = createOwner();
        Item item = itemRepository.create(
                owner.id(), "Ladder", "Steps", 5, ItemStatus.AVAILABLE);
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("available", persistedStatus(item.itemId()));
        createActiveRental(item.itemId());
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(item.itemId()));
        assertEquals("rented", persistedStatus(item.itemId()));
        itemService.delistItem(item.itemId());
        assertThrows(IllegalActionException.class, () -> itemService.delistItem(item.itemId()));
        assertEquals("unlisted", persistedStatus(item.itemId()));
    }

    @Test
    void rejectsMissingAndForeignItemsForLookupAndStatusChanges() throws Exception {
        createOwner();
        int other = userRepository.create("other", null).id();
        Item foreign = itemRepository.create(other, "Tent", "Camping", 5, ItemStatus.AVAILABLE);

        for (int id : new int[]{999, foreign.itemId()}) {
            assertThrows(IllegalActionException.class, () -> itemService.getOwnedItemById(id));
            assertThrows(IllegalActionException.class, () -> itemService.delistItem(id));
            assertThrows(IllegalActionException.class, () -> itemService.relistItem(id));
        }
        assertEquals("available", persistedStatus(foreign.itemId()));
    }

    @Test
    void switchingAccountsIsolatesInventoryAndItemAccess() throws Exception {
        createOwner();
        Item ownerItem = itemService.createItem("Ladder", "Steps", 5);
        userService.register("other", "password");
        userService.login("other", "password");
        assertTrue(itemService.getInventory().isEmpty());
        assertThrows(IllegalActionException.class, () -> itemService.getOwnedItemById(ownerItem.itemId()));
        Item otherItem = itemService.createItem("Tent", "Camping", 8);

        userService.login("owner", "password");
        assertEquals(List.of(ownerItem), itemService.getInventory());
        assertThrows(IllegalActionException.class, () -> itemService.getOwnedItemById(otherItem.itemId()));
    }

    @Test
    void requiresAnOwnerForAllOperations() throws Exception {
        assertThrows(IllegalActionException.class, () -> itemService.createItem("Ladder", "Steps", 5));
        assertThrows(IllegalActionException.class, itemService::getInventory);
        assertThrows(IllegalActionException.class, itemService::getAvailableItems);
        assertThrows(IllegalActionException.class, itemService::getRentedItems);
        assertThrows(IllegalActionException.class, () -> itemService.getOwnedItemById(1));
        assertThrows(IllegalActionException.class, () -> itemService.delistItem(1));
        assertThrows(IllegalActionException.class, () -> itemService.relistItem(1));
        assertEquals(0, countItems());
    }

    @Test
    void rejectsInvalidFieldsBeforeWriting() throws Exception {
        createOwner();
        for (String invalid : new String[]{null, "", " "}) {
            assertThrows(InvalidInputException.class, () -> itemService.createItem(invalid, "Steps", 1));
            assertThrows(InvalidInputException.class, () -> itemService.createItem("Ladder", invalid, 1));
        }
        for (float invalid : new float[]{-1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            assertThrows(InvalidInputException.class, () -> itemService.createItem("Ladder", "Steps", invalid));
        }
        assertEquals(0, countItems());
    }

    @Test
    void rejectsStaleStatusUpdatesAndActiveRentalRelistingAtRepositoryBoundary() throws Exception {
        User owner = createOwner();
        Item item = itemRepository.create(
                owner.id(), "Ladder", "Steps", 5, ItemStatus.AVAILABLE);
        assertThrows(RepositoryException.class,
                () -> itemRepository.updateStatus(item.itemId(), ItemStatus.RENTED, ItemStatus.UNLISTED));
        assertEquals("available", persistedStatus(item.itemId()));

        createActiveRental(item.itemId());
        itemRepository.updateStatus(item.itemId(), ItemStatus.RENTED, ItemStatus.UNLISTED);
        assertThrows(RepositoryException.class,
                () -> itemRepository.updateStatus(item.itemId(), ItemStatus.UNLISTED, ItemStatus.AVAILABLE));
        assertEquals("unlisted", persistedStatus(item.itemId()));
    }

    @Test
    void surfacesDatabaseFailuresInsteadOfReturningSuccess() throws Exception {
        User owner = createOwner();
        Item item = itemRepository.create(
                owner.id(), "Ladder", "Steps", 5, ItemStatus.UNLISTED);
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

    private Rental createActiveRental(int itemId) throws RepositoryException, BusinessException {
        User renter = userService.register("renter", "password");
        Rental rental = new Rental(
                0, itemId, renter.id(),
                "2026-11-01 09:00", "2026-11-03 09:00",
                null, RentalStatus.ACTIVE);
        return rentalRepository.createAndRentItem(rental, ItemStatus.RENTED);
    }

    private User createOwner() throws Exception {
        User user = userService.register("owner", "password");
        userService.login("owner", "password");
        return user;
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

    @Test
    void createItemWithNullName() throws Exception {
        User owner = createOwner();
        assertThrows(NotNullConstraintException.class, () -> itemRepository.create(owner.id(), null, "description", 1.11F, ItemStatus.AVAILABLE));
        assertEquals(0, countItems());
    }

    @Test
    void rejectsItemWithNegativeCost() throws Exception {
        User owner = createOwner();
        assertThrows(CheckConstraintException.class, () -> itemRepository.create(owner.id(), "Ladder", "Wooden", -1F, ItemStatus.AVAILABLE));
        assertEquals(0, countItems());
    }

    @Test
    void reportsWhenItemInsertIsIgnored() throws Exception {
        User owner = createOwner();

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER ignore_item_insert
                    BEFORE INSERT ON listed_items
                    BEGIN
                    SELECT RAISE(IGNORE);
                    END;
                    """);
        }

        RepositoryException exception = assertThrows(
                RepositoryException.class,
                () -> itemRepository.create(owner.id(), "Ladder", "Wooden", 5F, ItemStatus.AVAILABLE));

        assertEquals("Creating item did not return an id", exception.getMessage());
        assertEquals(0, countItems());
    }

    @Test
    void reportsWhenCreatedItemCannotBeReloaded() throws Exception {
        User owner = createOwner();

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TRIGGER remove_created_item
                AFTER INSERT ON listed_items
                BEGIN
                    DELETE FROM listed_items
                    WHERE item_id = NEW.item_id;
                END
                """);
        }

        assertThrows(NotFoundException.class, () ->
                itemRepository.create(
                        owner.id(), "Ladder", "Wooden",
                        5F, ItemStatus.AVAILABLE));

        assertEquals(0, countItems());
    }

    @Test
    void rejectsInvalidItemStatusDuringInsert() throws Exception {
        User owner = createOwner();

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TRIGGER set_invalid_item_status
                AFTER INSERT ON listed_items
                BEGIN
                    UPDATE listed_items
                    SET status = 'broken'
                    WHERE item_id = NEW.item_id;
                END
                """);
        }

        assertThrows(CheckConstraintException.class, () ->
                itemRepository.create(
                        owner.id(), "Ladder", "Wooden",
                        5F, ItemStatus.AVAILABLE));

        assertEquals(0, countItems());
    }
    @Test
    void persistsFreeListingAndRejectsNegativeCostWithoutAdditionalRows() throws Exception {
        createOwner();
        Item free = itemService.createItem("Free ladder", "Shared tool", 0);
        assertThrows(InvalidInputException.class, () -> itemService.createItem("Bad", "Negative", -1));
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT item_id, cost_per_day FROM listed_items")) {
            assertTrue(result.next());
            assertEquals(free.itemId(), result.getInt("item_id"));
            assertEquals(0, result.getFloat("cost_per_day"));
            assertFalse(result.next());
        }
    }

    @Test
    void rentedItemQueryTranslatesClosedConnectionFailure() throws Exception {
        createOwner();
        connection.close();
        RepositoryException error = assertThrows(RepositoryException.class, itemService::getRentedItems);
        assertEquals("db.sql_error", error.getError());
        assertInstanceOf(SQLException.class, error.getCause());
    }

}
