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
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RentalServiceTest {
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-02T18:20:45Z"),
            ZoneOffset.UTC);

    private SQLite db;
    private Path databaseFile;
    private Connection connection;
    private UserRepository userRepository;
    private ItemRepository itemRepository;
    private RentalRepository rentalRepository;
    private UserService userService;
    private ItemService itemService;
    private RentalService rentalService;

    @BeforeEach
    void setUp() throws Exception {
        databaseFile = Files.createTempFile("rental-service-test-", ".db");
        db = new SQLite(databaseFile);
        connection = db.getConnection();

        userRepository = new UserRepository(connection);
        itemRepository = new ItemRepository(connection);
        rentalRepository = new RentalRepository(connection);
        userService = new UserService(userRepository);
        itemService = new ItemService(itemRepository, userService);
        rentalService = new RentalService(itemRepository, rentalRepository, userService, itemService, FIXED_CLOCK);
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
    void requiresAnOwnerBeforeListingOrRecordingRentals() throws Exception {
        assertThrows(IllegalActionException.class, rentalService::getAvailableItems);
        assertThrows(IllegalActionException.class, rentalService::getActiveRentals);
        assertThrows(IllegalActionException.class, () -> rentalService.recordRental(1, 1));
        assertEquals(0, countRows("rentals"));
    }

    @Test
    void supportsDefaultClockConstructor() throws Exception {
        createOwner();
        RentalService service = new RentalService(itemRepository, rentalRepository, userService, itemService);

        assertTrue(service.getAvailableItems().isEmpty());
    }

    @Test
    void listsOthersAvailableItemsAndOwnersActiveRentalsInDueDateOrder() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        createItem(owner.id(), "Ladder", "available");
        int earlierDueItem = createItem(owner.id(), "Drill", "rented");
        int laterDueItem = createItem(owner.id(), "Tent", "rented");
        int availableItem = createItem(userRepository.create("other-owner", null).id(), "Other item", "available");
        int laterRental = createRental(laterDueItem, renter.id(), "2026-11-05 10:00", null, "active");
        int earlierRental = createRental(earlierDueItem, renter.id(), "2026-11-03 10:00", null, "active");

        assertEquals(List.of(availableItem), rentalService.getAvailableItems().stream().map(Item::itemId).toList());
        assertEquals(List.of(earlierRental, laterRental),
                rentalService.getActiveRentals().stream().map(Rental::rentalId).toList());
    }

    @Test
    void recordsRentalWithCorrectDatesAndRentedItemStatus() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "available");

        userService.login("renter", "password");
        Rental rental = rentalService.recordRental(itemId, 3);

        assertEquals("rented", itemStatus(itemId));
        assertEquals(1, countRows("rentals"));
        assertEquals(2, countRows("users"), "An existing renter should be reused");

        try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT item_id, renter_id, start_time, end_time, status, returned_at
                    FROM rentals
                    WHERE rental_id = ?
                    """)) {
            statement.setInt(1, rental.rentalId());
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals(itemId, result.getInt("item_id"));
                assertEquals(renter.id(), result.getInt("renter_id"));
                assertEquals("2026-11-02 18:20", result.getString("start_time"));
                assertEquals("2026-11-05 18:20", result.getString("end_time"));
                assertEquals("active", result.getString("status"));
                assertNull(result.getString("returned_at"));
            }
        }
    }

    @Test
    void rejectsRentingOwnItemWithoutChangingDatabase() throws Exception {
        User owner = createOwner();
        int itemId = createItem(owner.id(), "Ladder", "available");
        IllegalActionException error = assertThrows(IllegalActionException.class,
                () -> rentalService.recordRental(itemId, 1));
        assertEquals("item.owner", error.getError());
        assertEquals(1, countRows("users"));
        assertEquals(0, countRows("rentals"));
        assertEquals("available", itemStatus(itemId));
    }

    @Test
    void rejectsReturnByRenterWithoutChangingRentalOrItem() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "rented");
        int rentalId = createRental(itemId, renter.id(), "2026-10-30 09:00", "2026-10-31 09:00", "active");
        userService.login("renter", "password");
        IllegalActionException error = assertThrows(IllegalActionException.class,
                () -> rentalService.confirmReturn(rentalId));
        assertEquals("item.not_owner", error.getError());
        assertEquals("rented", itemStatus(itemId));
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT status, returned_at FROM rentals WHERE rental_id=" + rentalId)) {
            assertTrue(result.next());
            assertEquals("active", result.getString("status"));
            assertNull(result.getString("returned_at"));
        }
    }

    @Test
    void rejectsInvalidRentalInputsWithoutChangingTheDatabase() throws Exception {
        User owner = createOwner();
        int itemId = createItem(owner.id(), "Ladder", "available");

        assertThrows(InvalidInputException.class, () -> rentalService.recordRental(0, 1));
        assertThrows(InvalidInputException.class, () -> rentalService.recordRental(-1, 1));
        assertThrows(InvalidInputException.class, () -> rentalService.recordRental(itemId, 0));
        assertThrows(InvalidInputException.class, () -> rentalService.recordRental(itemId, -1));

        assertEquals(0, countRows("rentals"));
        assertEquals("available", itemStatus(itemId));
    }

    @Test
    void rejectsMissingOwnOrUnavailableItems() throws Exception {
        User owner = createOwner();
        User otherOwner = userService.register("other-owner", "password");
        int missingItem = 999;
        int ownItem = createItem(owner.id(), "Owner item", "available");
        int rentedItem = createItem(owner.id(), "Drill", "rented");
        int unlistedItem = createItem(owner.id(), "Tent", "unlisted");

        assertThrows(IllegalActionException.class, () -> rentalService.recordRental(missingItem, 1));
        assertThrows(IllegalActionException.class, () -> rentalService.recordRental(ownItem, 1));
        assertThrows(IllegalActionException.class, () -> rentalService.recordRental(rentedItem, 1));
        assertThrows(IllegalActionException.class, () -> rentalService.recordRental(unlistedItem, 1));
        assertEquals(0, countRows("rentals"));
    }

    @Test
    void findsRentalDetailsAndRejectsMissingOrForeignRental() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        User otherOwner = userRepository.create("other-owner", null);
        int ownItem = createItem(owner.id(), "Ladder", "rented");
        int foreignItem = createItem(otherOwner.id(), "Other item", "rented");
        int ownRental = createRental(ownItem, renter.id(), "2026-11-02 18:20", null, "active");
        int foreignRental = createRental(foreignItem, renter.id(), "2026-11-02 18:20", null, "active");

        assertEquals(ownRental, rentalService.getRentalById(ownRental).rentalId());
        assertThrows(IllegalActionException.class, () -> rentalService.getRentalById(999));
        assertThrows(IllegalActionException.class, () -> rentalService.getRentalById(foreignRental));
    }

    @Test
    void confirmsReturnAndMakesRentedItemAvailable() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "rented");
        int rentalId = createRental(itemId, renter.id(), "2026-11-01 09:00", null, "active");

        rentalService.confirmReturn(rentalId);

        assertEquals("available", itemStatus(itemId));
        assertEquals(0, rentalService.getActiveRentals().size());

        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT status, returned_at
                FROM rentals
                WHERE rental_id = ?
                """)) {
            statement.setInt(1, rentalId);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("closed", result.getString("status"));
                assertEquals("2026-11-02 18:20", result.getString("returned_at"));
            }
        }
    }

    @Test
    void keepsDelistedItemUnlistedAfterReturn() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "unlisted");
        int rentalId = createRental(itemId, renter.id(), "2026-11-01 09:00", null, "active");

        rentalService.confirmReturn(rentalId);

        assertEquals("unlisted", itemStatus(itemId));

        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT status, returned_at
                FROM rentals
                WHERE rental_id = ?
                """)) {
            statement.setInt(1, rentalId);

            try(ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("closed", result.getString("status"));
                assertEquals("2026-11-02 18:20", result.getString("returned_at"));
            }
        }
    }

    @Test
    void rejectsUnknownOrAlreadyClosedReturns() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "available");
        int closedRental = createRental(itemId, renter.id(), "2026-10-30 09:00", "2026-10-31 09:00", "closed");

        assertThrows(IllegalActionException.class, () -> rentalService.confirmReturn(999));
        assertThrows(IllegalActionException.class, () -> rentalService.confirmReturn(closedRental));
        assertEquals("available", itemStatus(itemId));
        assertEquals(1, countRows("rentals"));

        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT status, returned_at
                FROM rentals
                WHERE rental_id = ?
                """)) {
            statement.setInt(1, closedRental);

            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("closed", result.getString("status"));
                assertEquals("2026-10-31 09:00", result.getString("returned_at"));
            }
        }
    }

    @Test
    void rollsBackRentalCreationIfItemStatusCannotBeUpdated() throws Exception {
        User owner = createOwner();
        userService.register("renter", "password");
        userService.login("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "available");
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER reject_item_rent
                    BEFORE UPDATE ON listed_items
                    BEGIN
                        SELECT RAISE(ABORT, 'status update rejected');
                    END
                    """);
        }

        assertThrows(RepositoryException.class, () -> rentalService.recordRental(itemId, 1));
        assertEquals(0, countRows("rentals"));
        assertEquals("available", itemStatus(itemId));
    }

    @Test
    void rollsBackReturnIfItemStatusCannotBeUpdated() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "rented");
        int rentalId = createRental(itemId, renter.id(), "2026-11-01 09:00", null, "active");
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER reject_item_return
                    BEFORE UPDATE ON listed_items
                    BEGIN
                        SELECT RAISE(ABORT, 'status update rejected');
                    END
                    """);
        }

        assertThrows(RepositoryException.class, () -> rentalService.confirmReturn(rentalId));
        assertEquals("active", rentalStatus(rentalId));
        assertEquals("rented", itemStatus(itemId));
    }

    @Test
    void translatesItemQueryAndMappingFailures() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE listed_items");
        }
        assertThrows(RepositoryException.class, () -> itemRepository.findById(1));
        assertThrows(RepositoryException.class, () -> itemRepository.findAvailableExcludingOwner(1));

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE listed_items (
                        item_id INTEGER PRIMARY KEY,
                        owner_id INTEGER,
                        item_name TEXT,
                        description TEXT,
                        cost_per_day REAL,
                        created_at TEXT,
                        status TEXT
                    )
                    """);
            statement.execute("""
                    INSERT INTO listed_items
                    VALUES (1, 1, 'Broken', 'bad status', 1, '2026-11-02 18:20', 'unknown')
                    """);
        }
        assertThrows(MappingException.class, () -> itemRepository.findById(1));
        try (Statement statement = connection.createStatement()) {
            statement.execute("UPDATE listed_items SET status = NULL WHERE item_id = 1");
        }
        MappingException exception = assertThrows(MappingException.class, () -> itemRepository.findById(1));
        assertEquals("Item status is NULL", exception.getMessage());
    }

    @Test
    void translatesRentalQueryAndMappingFailures() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "rented");
        int rentalId = createRental(itemId, renter.id(), "2026-11-03 18:20", null, "active");

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA ignore_check_constraints = ON");
            statement.execute("UPDATE rentals SET status = 'unknown' WHERE rental_id = " + rentalId);
        }
        assertThrows(RepositoryException.class, () -> rentalRepository.findById(rentalId));

        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE rentals");
        }
        assertThrows(RepositoryException.class, () -> rentalRepository.findById(rentalId));
        assertThrows(RepositoryException.class, () -> rentalRepository.findActiveByOwner(owner.id()));
    }

    @Test
    void rollsBackUnexpectedRuntimeFailureDuringRentalCreation() throws Exception {
        User owner = createOwner();
        int itemId = createItem(owner.id(), "Ladder", "available");
        Rental invalidRental = new Rental(
                0, itemId, owner.id(), "2026-11-02 18:20", "2026-11-03 18:20", null, null);

        assertThrows(NullPointerException.class,
                () -> rentalRepository.createAndRentItem(invalidRental, ItemStatus.RENTED));
        assertEquals(0, countRows("rentals"));
        assertEquals("available", itemStatus(itemId));
    }

    @Test
    void rollsBackWhenRentalInsertIsIgnored() throws Exception {
        User owner = createOwner();
        int itemId = createItem(owner.id(), "Ladder", "available");
        Rental rental = new Rental(
                0, itemId, owner.id(), "2026-11-02 18:20", "2026-11-03 18:20", null, RentalStatus.ACTIVE);
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER ignore_rental_insert
                    BEFORE INSERT ON rentals
                    BEGIN
                        SELECT RAISE(IGNORE);
                    END
                    """);
        }

        assertThrows(RepositoryException.class,
                () -> rentalRepository.createAndRentItem(rental, ItemStatus.RENTED));
        assertEquals(0, countRows("rentals"));
        assertEquals("available", itemStatus(itemId));
    }

    @Test
    void rollsBackIfItemDisappearsBeforeTheStatusUpdate() throws Exception {
        User owner = createOwner();
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = OFF");
        }
        Rental rental = new Rental(
                0, 999, owner.id(), "2026-11-02 18:20", "2026-11-03 18:20", null, RentalStatus.ACTIVE);

        assertThrows(RepositoryException.class,
                () -> rentalRepository.createAndRentItem(rental, ItemStatus.RENTED));
        assertEquals(0, countRows("rentals"));
    }

    @Test
    void refusesToCloseARentalThatIsNoLongerActive() throws Exception {
        User owner = createOwner();
        User renter = userService.register("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "rented");
        int rentalId = createRental(itemId, renter.id(), "2026-11-03 18:20", null, "active");
        Rental staleRental = rentalRepository.findById(rentalId).orElseThrow();
        rentalRepository.closeRentalAndReturnItem(
                staleRental, "2026-11-02 18:20", ItemStatus.AVAILABLE);

        assertThrows(RepositoryException.class, () -> rentalRepository.closeRentalAndReturnItem(
                staleRental, "2026-11-02 18:20", ItemStatus.AVAILABLE));
        assertEquals("available", itemStatus(itemId));
    }

    @Test
    void reportsFailureToStartTransactionOnClosedConnection() throws Exception {
        User owner = createOwner();
        int itemId = createItem(owner.id(), "Ladder", "available");
        connection.close();
        Rental invalidRental = new Rental(
                0, itemId, owner.id(), "2026-11-02 18:20", "2026-11-03 18:20", null, RentalStatus.ACTIVE);

        assertThrows(RepositoryException.class,
                () -> rentalRepository.createAndRentItem(invalidRental, ItemStatus.RENTED));
    }

    private User createOwner() throws Exception {
        User user = userService.register("owner", "password");
        userService.login("owner", "password");
        return user;
    }

    private int createItem(int ownerId, String name, String status) throws RepositoryException {
        return itemRepository.create(ownerId, name, "test item", 5,
                ItemStatus.valueOf(status.toUpperCase(java.util.Locale.ROOT))).itemId();
    }

    private int createRental(int itemId, int renterId, String endTime, String returnedAt, String status)
            throws RepositoryException {
        ItemStatus itemStatus = itemRepository.findById(itemId).orElseThrow().status();
        Rental rental = new Rental(0, itemId, renterId, "2026-11-01 09:00",
                endTime, null, RentalStatus.ACTIVE);
        Rental created = rentalRepository.createAndRentItem(rental,
                itemStatus == ItemStatus.UNLISTED ? ItemStatus.UNLISTED : ItemStatus.RENTED);
        if (RentalStatus.CLOSED.name().equalsIgnoreCase(status)) {
            rentalRepository.closeRentalAndReturnItem(created, returnedAt, itemStatus);
        }
        return created.rentalId();
    }

    private int countRows(String table) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            if (!result.next()) {
                throw new IllegalStateException("Count query returned no rows");
            }
            return result.getInt(1);
        }
    }

    private String itemStatus(int itemId) throws Exception {
        return statusFor("SELECT status FROM listed_items WHERE item_id = " + itemId);
    }

    private String rentalStatus(int rentalId) throws Exception {
        return statusFor("SELECT status FROM rentals WHERE rental_id = " + rentalId);
    }

    private String statusFor(String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            if (!result.next()) {
                throw new IllegalStateException("Status query returned no rows");
            }
            return result.getString(1);
        }
    }

    @Test
    void rejectsRentalForNonexistentItem() throws Exception {
        User renter = userService.register("renter", "password");

        Rental rental = new Rental(0, 999, renter.id(), "2026-11-05 10:00", "2026-11-06 10:00", null, RentalStatus.ACTIVE);

        assertThrows(ForeignKeyConstraintException.class, () -> rentalRepository.createAndRentItem(rental, ItemStatus.RENTED));

        assertEquals(0, countRows("rentals"));
    }

    @Test
    void rejectsRentalWithNullStatusWhenMapping() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE rentals");

            statement.execute("""
                CREATE TABLE rentals (
                    rental_id INTEGER PRIMARY KEY,
                    item_id INTEGER,
                    renter_id INTEGER,
                    start_time TEXT,
                    end_time TEXT,
                    returned_at TEXT,
                    status TEXT
                )
                """);

            statement.execute("""
                INSERT INTO rentals
                VALUES (
                    1, 1, 1,
                    '2026-11-05 10:00',
                    '2026-11-06 10:00',
                    NULL, NULL
                )
                """);
        }

        MappingException exception = assertThrows(
                MappingException.class,
                () -> rentalRepository.findById(1));

        assertEquals("Rental status is NULL", exception.getMessage());
    }

    @Test
    void preservesOriginalFailureWhenTransactionAlreadyRolledBack() throws Exception {
        User owner = createOwner();
        userService.register("renter", "password");
        userService.login("renter", "password");
        int itemId = createItem(owner.id(), "Ladder", "available");

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TRIGGER rollback_item_update
                BEFORE UPDATE ON listed_items
                BEGIN
                    SELECT RAISE(ROLLBACK, 'forced transaction rollback');
                END
                """);
        }

        RepositoryException exception = assertThrows(
                RepositoryException.class,
                () -> rentalService.recordRental(itemId, 1));

        assertTrue(exception.getCause().getMessage()
                .contains("forced transaction rollback"));

        assertEquals(0, countRows("rentals"));
        assertEquals("available", itemStatus(itemId));
        assertTrue(exception.getCause().getSuppressed().length > 0, "Original SQL failure should retain the rollback failure");
        assertTrue(exception.getSuppressed().length > 0, "Repository exception should retain the auto-commit restoration failure");
    }

    @Test
    void reportsRestoreFailureAfterRentalWasCommitted() throws Exception {
        User owner = createOwner();
        int itemId = createItem(owner.id(), "Ladder", "available");

        SQLException restoreFailure =
                new SQLException("forced auto-commit restoration failure");

        Connection wrapped = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("setAutoCommit")
                            && Boolean.TRUE.equals(args[0])) {
                        throw restoreFailure;
                    }

                    try {
                        return method.invoke(connection, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });

        RentalRepository repository = new RentalRepository(wrapped);

        Rental rental = new Rental(
                0, itemId, owner.id(),
                "2026-11-06 10:00",
                "2026-11-07 10:00",
                null, RentalStatus.ACTIVE);

        try {
            RepositoryException exception = assertThrows(
                    RepositoryException.class,
                    () -> repository.createAndRentItem(
                            rental, ItemStatus.RENTED));

            assertEquals(
                    "Could not restore database connection",
                    exception.getMessage());
            assertSame(restoreFailure, exception.getCause());

            assertEquals(1, countRows("rentals"));
            assertEquals("rented", itemStatus(itemId));
        } finally {
            connection.setAutoCommit(true);
        }
    }
}
