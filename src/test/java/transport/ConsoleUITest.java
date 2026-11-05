package transport;

import exceptions.BusinessException;
import exceptions.IllegalActionException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import infrastructure.SQLite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.pages.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

public class ConsoleUITest {
    private SQLite db;
    private Connection connection;
    private UserService userService;
    private ItemService itemService;
    private RentalService rentalService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        Path databasePath = tempDir.resolve("test.db");
        this.db = new SQLite(databasePath);
        this.connection = db.getConnection();

        UserRepository userRepository = new UserRepository(connection);
        RentalRepository rentalRepository = new RentalRepository(connection);
        ItemRepository itemRepository = new ItemRepository(connection);
        this.userService = new UserService(userRepository);
        this.itemService = new ItemService(itemRepository, userService);
        this.rentalService = new RentalService(itemRepository, rentalRepository, userService);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
    }

    void seedTestData() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    INSERT OR IGNORE INTO users (id, username, password) VALUES
                      (1, 'liisa',  NULL),
                      (2, 'meelis', NULL),
                      (3, 'marili', NULL),
                      (4, 'siim',   NULL);
                    """);
            statement.execute("""
                    INSERT INTO listed_items (item_id, owner_id, item_name, description, cost_per_day, status) VALUES
                      (1,  1, 'Ladder',          '6-step aluminium ladder',   5, 'available'),
                      (2,  1, 'Drill',           'Cordless hammer drill',     4, 'rented'),
                      (3,  1, 'Tent',            '4-person dome tent',        8, 'unlisted'),
                      (4,  1, 'Pressure washer', 'Electric, 110 bar',         7, 'available'),
                      (5,  1, 'Sander',          'Random orbital sander',     3, 'available'),
                      (6,  1, 'Chainsaw',        'Petrol, 40cm bar',          9, 'rented'),
                      (7,  1, 'Gazebo',          '3x3m pop-up gazebo',        6, 'available'),
                      (8,  1, 'Wheelbarrow',     '90L builder''s barrow',     2, 'available'),
                      (9,  1, 'Hedge trimmer',   'Electric, 60cm blade',      4, 'available'),
                      (10, 1, 'Tile cutter',     'Manual, 600mm',             5, 'rented'),
                      (11, 1, 'Cement mixer',    '120L drum',                12, 'rented'),
                      (12, 1, 'Scaffold tower',  '4m working height',        15, 'rented'),
                      (13, 1, 'Generator',       'Petrol, 2.2kW',            10, 'rented'),
                      (14, 1, 'Jigsaw',          'Corded, variable speed',    3, 'unlisted');
                    """);
            statement.execute("""
                    INSERT INTO rentals (rental_id, item_id, renter_id, start_time, end_time, returned_at, status) VALUES
                      (1, 2,  2, '2026-06-16 14:30', '2026-06-19 14:30', NULL,               'active'),
                      (2, 6,  3, '2026-06-17 09:00', '2026-06-20 09:00', NULL,               'active'),
                      (3, 10, 4, '2026-06-15 12:00', '2026-06-18 12:00', NULL,               'active'),
                      (4, 11, 2, '2026-06-18 10:00', '2026-06-22 10:00', NULL,               'active'),
                      (5, 12, 3, '2026-06-14 08:00', '2026-06-17 08:00', NULL,               'active'),
                      (6, 13, 4, '2026-06-17 16:00', '2026-06-21 16:00', NULL,               'active'),
                      (7, 1,  4, '2026-06-01 10:00', '2026-06-05 10:00', '2026-06-05 12:10', 'closed');
                    """);
        }
    }

    @Test
    void showsLoginOnFirstLaunch() throws BusinessException, UserNotFoundException, RepositoryException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setIn(new ByteArrayInputStream(("siim\n5\n").getBytes(StandardCharsets.UTF_8)));
                ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
                ui.run();
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("Name:"));
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void showLoginReturnsOnEOF() throws BusinessException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setIn(new ByteArrayInputStream(("").getBytes(StandardCharsets.UTF_8)));
                ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
                assertThrows(BusinessException.class, ui::run);
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("Name:"));
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void showsMainMenu() throws Exception {
        seedTestData();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                String commands =
                        "1\ntest\ntest\n5.53\n" +       // List an item
                        "2\n6\n6\n6\n7\n1\n2\n7\n" +    // Show my inventory
                        "3\n1\nsiim\n3\n7\n" +          // Record a rental
                        "4\n3\n1\n7\n" +                // Confirm a return
                        "5\n";                          // Exit
                System.setIn(new ByteArrayInputStream((commands).getBytes(StandardCharsets.UTF_8)));

                ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
                ui.run();
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("=== Rental tracker ==="));
            assertTrue(printed.contains("=== List an item ==="));
            assertTrue(printed.contains("=== My inventory ==="));
            assertTrue(printed.contains("=== Ladder ==="));
            assertTrue(printed.contains("=== Record a rental ==="));
            assertTrue(printed.contains("=== Add new rental ==="));
            assertTrue(printed.contains("=== Confirm a return ==="));
            assertTrue(printed.contains("=== Drill ==="));
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void showMainMenuReturnsOnEOF() {
        InputStream originalInput = System.in;
        try {
            System.setIn(new ByteArrayInputStream(new byte[0]));
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);

            assertDoesNotThrow(ui::showMainMenu);
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void mainMenuContinuesAfterRepositoryFailure() throws Exception {
        userService.createOwner("liisa");
        connection.close();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try (PrintStream capturedOutput =
                     new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            System.setIn(new ByteArrayInputStream(
                    "2\n5\n".getBytes(StandardCharsets.UTF_8)));

            ConsoleUI ui = new ConsoleUI(
                    itemService, userService, rentalService);

            assertDoesNotThrow(ui::showMainMenu);
        } finally {
            System.setOut(originalOutput);
            System.setIn(originalInput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);
        String header = "=== Rental tracker ===";

        int firstMenu = printed.indexOf(header);
        int secondMenu = printed.indexOf(header, firstMenu + header.length());

        assertTrue(firstMenu >= 0, "Main menu should appear initially");
        assertTrue(secondMenu > firstMenu,
                "Main menu should reappear after the repository failure");
    }

    @Test
    void showItemListInvalidList() throws SQLException {
        seedTestData();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner("")) {
                ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
                ConsoleInput input = new ConsoleInput(scanner);
                ItemList page = new ItemList("invalid-list", "InvalidList", ui, itemService, userService, rentalService, input, scanner);

                assertThrows(BusinessException.class, page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }
    }

    @Test
    void showItemListReturnsAtEOF() throws SQLException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
            ConsoleInput input = new ConsoleInput(scanner);
            ItemList page = new ItemList("inventory", "My inventory", ui, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemListBackFromLast() throws SQLException {
        seedTestData();
        try (Scanner scanner = new Scanner("6\n6\n6\n")) {
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
            ConsoleInput input = new ConsoleInput(scanner);
            ItemList page = new ItemList(
                    "inventory", "My inventory", ui,
                    itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void listAnItemReturnsWhenNameReachesEOF() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem("list-an-item", "List an item", itemService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void listAnItemReturnsWhenDescriptionReachesEOF() throws SQLException {
        try (Scanner scanner = new Scanner("Ladder\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem("list-an-item", "List an item", itemService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void listAnItemReturnsWhenCostPerDayReachesEOF() {
        try (Scanner scanner = new Scanner("Ladder\nWooden ladder\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem("list-an-item", "List an item", itemService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void addNewRentalShowsSingularDay() throws UserNotFoundException, BusinessException, RepositoryException, SQLException {
        seedTestData();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("siim\n1\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, itemService, userService, rentalService, input, scanner);

                page.show();
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("for 1 day"));
    }

    @Test
    void addNewRentalReturnsWhenNameReachesEOF() throws UserNotFoundException, IllegalActionException, RepositoryException, SQLException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void addNewRentalReturnsWhenDurationReachesEOF() throws UserNotFoundException, IllegalActionException, RepositoryException, SQLException {
        seedTestData();
        try (Scanner scanner = new Scanner("siim\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsReturnsAtEOF() throws UserNotFoundException, IllegalActionException, SQLException, RepositoryException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ItemDetails page = new ItemDetails("item-details", "Item details", 1, itemService, userService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsDelistsStatusChange() throws SQLException, UserNotFoundException, IllegalActionException, RepositoryException {
        seedTestData();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n1\n2\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                ItemDetails page = new ItemDetails("item-details", "Item details", 1, itemService, userService, input, scanner);

                assertDoesNotThrow(page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("1) Delist"));
        assertTrue(printed.contains("delisted"));
        assertTrue(printed.contains("1) Relist"));
        assertTrue(printed.contains("relisted"));
    }

    @Test
    void rentalDetailsReturnsAtEOF() throws BusinessException, SQLException, UserNotFoundException, RepositoryException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void rentalDetailsReturnsRentedItem() throws BusinessException, SQLException, UserNotFoundException, RepositoryException {
        seedTestData();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, itemService, userService, rentalService, input, scanner);

                assertDoesNotThrow(page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("returned"));
    }

    @Test
    void rentalDetailsBackLeavesRentalActive() throws SQLException, UserNotFoundException, BusinessException, RepositoryException {
        seedTestData();

        try (Scanner scanner = new Scanner("2\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }

        try (Statement statement = connection.createStatement();
             var result = statement.executeQuery("SELECT status, returned_at FROM rentals WHERE rental_id = 1")) {
            assertTrue(result.next());
            assertEquals("active", result.getString("status"));
            assertNull(result.getString("returned_at"));
        }
    }

    @Test
    void itemDetailsRejectsRelistingWhileRented() throws SQLException, IllegalActionException, RepositoryException, UserNotFoundException {
        seedTestData();
        itemService.delistItem(2);

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n2\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                ItemDetails page = new ItemDetails("item-details", "Item details", 2, itemService, userService, input, scanner);

                assertDoesNotThrow(page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Item must be returned before it can be relisted"));
    }

    @Test
    void itemDetailsHandlesItemAlreadyDelisted() throws SQLException, UserNotFoundException, IllegalActionException, RepositoryException {
        seedTestData();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n2\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                ItemDetails page = new ItemDetails("item-details", "Item details", 1, itemService, userService, input, scanner);

                itemService.delistItem(1);
                assertDoesNotThrow(page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Cannot delist from: UNLISTED"));
    }
}
