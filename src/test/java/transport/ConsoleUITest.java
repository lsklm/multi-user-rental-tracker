package transport;

import domain.Item;
import domain.ItemStatus;
import domain.Rental;
import domain.RentalStatus;
import domain.User;
import exceptions.*;
import infrastructure.PasswordHasher;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

public class ConsoleUITest {
    private SQLite db;
    private Connection connection;
    private UserRepository userRepository;
    private ItemRepository itemRepository;
    private RentalRepository rentalRepository;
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

        userRepository = new UserRepository(connection);
        rentalRepository = new RentalRepository(connection);
        itemRepository = new ItemRepository(connection);
        this.userService = new UserService(userRepository);
        this.itemService = new ItemService(itemRepository, userService);
        this.rentalService = new RentalService(itemRepository, rentalRepository, userService, itemService);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
    }

    void seedTestData() throws Exception {
        User user1 = userService.register("liisa", "password");
        User user2 = userService.register("meelis", "password");
        User user3 = userService.register("marili", "password");
        User user4 = userService.register("siim", "password");
        userService.login("liisa", "password");

        Item item1 = itemRepository.create(user1.id(), "Ladder",
                "6-step aluminium ladder", 5, ItemStatus.AVAILABLE);
        Item item2 = itemRepository.create(user1.id(), "Drill",
                "Cordless hammer drill", 4, ItemStatus.AVAILABLE);
        Item item3 = itemRepository.create(user1.id(), "Tent",
                "4-person dome tent", 8, ItemStatus.UNLISTED);
        Item item4 = itemRepository.create(user1.id(), "Pressure washer",
                "Electric, 110 bar", 7, ItemStatus.AVAILABLE);
        Item item5 = itemRepository.create(user1.id(), "Sander",
                "Random orbital sander", 3, ItemStatus.AVAILABLE);
        Item item6 = itemRepository.create(user1.id(), "Chainsaw",
                "Petrol, 40cm bar", 9, ItemStatus.AVAILABLE);
        Item item7 = itemRepository.create(user1.id(), "Gazebo",
                "3x3m pop-up gazebo", 6, ItemStatus.AVAILABLE);
        Item item8 = itemRepository.create(user1.id(), "Wheelbarrow",
                "90L builder's barrow", 2, ItemStatus.AVAILABLE);
        Item item9 = itemRepository.create(user1.id(), "Hedge trimmer",
                "Electric, 60cm blade", 4, ItemStatus.AVAILABLE);
        Item item10 = itemRepository.create(user1.id(), "Tile cutter",
                "Manual, 600mm", 5, ItemStatus.AVAILABLE);
        Item item11 = itemRepository.create(user1.id(), "Cement mixer",
                "120L drum", 12, ItemStatus.AVAILABLE);
        Item item12 = itemRepository.create(user1.id(), "Scaffold tower",
                "4m working height", 15, ItemStatus.AVAILABLE);
        Item item13 = itemRepository.create(user1.id(), "Generator",
                "Petrol, 2.2kW", 10, ItemStatus.AVAILABLE);
        Item item14 = itemRepository.create(user1.id(), "Jigsaw",
                "Corded, variable speed", 3, ItemStatus.UNLISTED);

        Rental rental1 = rentalRepository.createAndRentItem(
                new Rental(0, item2.itemId(), user2.id(),
                        "2026-06-16 14:30", "2026-06-19 14:30", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        Rental rental2 = rentalRepository.createAndRentItem(
                new Rental(0, item6.itemId(), user3.id(),
                        "2026-06-17 09:00", "2026-06-20 09:00", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        Rental rental3 = rentalRepository.createAndRentItem(
                new Rental(0, item10.itemId(), user4.id(),
                        "2026-06-15 12:00", "2026-06-18 12:00", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        Rental rental4 = rentalRepository.createAndRentItem(
                new Rental(0, item11.itemId(), user2.id(),
                        "2026-06-18 10:00", "2026-06-22 10:00", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        Rental rental5 = rentalRepository.createAndRentItem(
                new Rental(0, item12.itemId(), user3.id(),
                        "2026-06-14 08:00", "2026-06-17 08:00", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        Rental rental6 = rentalRepository.createAndRentItem(
                new Rental(0, item13.itemId(), user4.id(),
                        "2026-06-17 16:00", "2026-06-21 16:00", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        Rental rental7 = rentalRepository.createAndRentItem(
                new Rental(0, item1.itemId(), user4.id(),
                        "2026-06-01 10:00", "2026-06-05 10:00", null, RentalStatus.ACTIVE),
                ItemStatus.RENTED);
        rentalRepository.closeRentalAndReturnItem(rental7, "2026-06-05 12:10", ItemStatus.AVAILABLE);
    }

    @Test
    void showsLoginOnFirstLaunch() throws BusinessException, RepositoryException, InfrastructureException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setIn(new ByteArrayInputStream(("2\nsiim\n5\n").getBytes(StandardCharsets.UTF_8)));
                ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService, prompt -> "password".toCharArray());
                ui.run();
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("Username:"));
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void rejectsWrongPasswordAndUnknownUserBeforeAllowingLogin() throws Exception {
        User user = userService.register("siim", "password");
        InputStream originalInput = System.in;
        PrintStream originalOutput = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        var passwords = java.util.List.of("wrong", "password", "password").iterator();
        try (PrintStream captured = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            System.setIn(new ByteArrayInputStream(
                    "1\nsiim\n1\nunknown\n1\nsiim\n1\nLadder\nSteps\n5\n5\n".getBytes(StandardCharsets.UTF_8)));
            new ConsoleUI(itemService, userService, rentalService,
                    prompt -> passwords.next().toCharArray()).run();
        } finally {
            System.setIn(originalInput);
            System.setOut(originalOutput);
        }
        String printed = output.toString(StandardCharsets.UTF_8);
        assertEquals(2, printed.split("Invalid username or password", -1).length - 1);
        assertEquals(user.id(), itemRepository.findById(1).orElseThrow().ownerId());
        assertTrue(userService.getCurrentUser().isEmpty());
    }

    @Test
    void rejectsDuplicateRegistrationAndDoesNotEnterMenuOnPasswordEof() throws Exception {
        userService.register("siim", "password");
        InputStream originalInput = System.in;
        PrintStream originalOutput = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        try (PrintStream captured = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            System.setIn(new ByteArrayInputStream(
                    "2\nsiim\n1\nsiim\n".getBytes(StandardCharsets.UTF_8)));
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService,
                    prompt -> calls.getAndIncrement() == 0 ? "password".toCharArray() : null);
            assertThrows(BusinessException.class, ui::run);
        } finally {
            System.setIn(originalInput);
            System.setOut(originalOutput);
        }
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Username is already taken"));
        assertFalse(printed.contains("=== Rental tracker ==="));
        assertTrue(userService.getCurrentUser().isEmpty());
    }

    @Test
    void existingSessionCannotBypassLoginOnNewRun() throws Exception {
        userService.register("siim", "password");
        userService.login("siim", "password");
        InputStream originalInput = System.in;
        PrintStream originalOutput = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream captured = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            System.setIn(new ByteArrayInputStream("1\nsiim\n".getBytes(StandardCharsets.UTF_8)));
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService,
                    prompt -> "wrong".toCharArray());
            assertThrows(BusinessException.class, ui::run);
        } finally {
            System.setIn(originalInput);
            System.setOut(originalOutput);
        }
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("Invalid username or password"));
        assertFalse(output.toString(StandardCharsets.UTF_8).contains("=== Rental tracker ==="));
        assertTrue(userService.getCurrentUser().isEmpty());
    }

    @Test
    void showLoginReturnsOnEOF() {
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

            assertTrue(printed.contains("Log in"));
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void showsMainMenu() throws Exception {
        seedTestData();
        itemRepository.create(2, "Radio",
                "FM", 5, ItemStatus.AVAILABLE);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                String commands =
                        "1\nliisa\n" +                  // Log in
                        "1\ntest\ntest\n5.53\n" +       // List an item
                        "2\n6\n6\n6\n7\n1\n2\n7\n" +    // Show my inventory
                        "3\n1\n3\n1\n" +                // Record a rental
                        "4\n3\n1\n6\n" +                // Confirm a return
                        "5\n";                          // Exit
                System.setIn(new ByteArrayInputStream((commands).getBytes(StandardCharsets.UTF_8)));

                ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService, prompt -> "password".toCharArray());
                ui.run();
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("=== Rental tracker ==="));
            assertTrue(printed.contains("=== List an item ==="));
            assertTrue(printed.contains("=== My inventory ==="));
            assertTrue(printed.contains("=== Ladder ==="));
            assertTrue(printed.contains("=== Browse listings ==="));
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
        userService.register("liisa", "password");
        userService.login("liisa", "password");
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
    void showItemListInvalidList() throws Exception {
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
    void showItemListReturnsAtEOF() throws Exception {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
            ConsoleInput input = new ConsoleInput(scanner);
            ItemList page = new ItemList("inventory", "My inventory", ui, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemListBackFromLast() throws Exception {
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
    void listingStillReportsSuccessWhenLogWriteFailsAfterSaving() throws Exception {
        int ownerId = userService.register("liisa", "password").id();
        userService.login("liisa", "password");
        String previousPath = System.getProperty("rental.log.path");
        PrintStream previousOut = System.out;
        PrintStream previousErr = System.err;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        // A directory cannot be opened as a log file, even with elevated permissions.
        Path logDirectory = Files.createDirectory(tempDir.resolve("log-directory"));

        try (Scanner scanner = new Scanner("Ladder\nSix steps\n5\n");
             PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
             PrintStream err = new PrintStream(errors, true, StandardCharsets.UTF_8)) {
            System.setProperty("rental.log.path", logDirectory.toString());
            System.setOut(out);
            System.setErr(err);
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem(
                    "list-an-item", "List an item", itemService, input, scanner);

            assertDoesNotThrow(page::show);

            assertTrue(output.toString(StandardCharsets.UTF_8)
                    .contains("Ladder added to inventory."));
            assertTrue(errors.toString(StandardCharsets.UTF_8)
                    .contains("Warning: the operation succeeded, but the application log could not be written."));
            try (Statement statement = connection.createStatement();
                 var result = statement.executeQuery("SELECT * FROM listed_items")) {
                assertTrue(result.next());
                assertEquals(ownerId, result.getInt("owner_id"));
                assertEquals("Ladder", result.getString("item_name"));
                assertEquals("Six steps", result.getString("description"));
                assertEquals(5f, result.getFloat("cost_per_day"));
                assertEquals("available", result.getString("status"));
                assertFalse(result.next(), "Only one item should have been saved");
            }
        } finally {
            System.setOut(previousOut);
            System.setErr(previousErr);
            restoreLogPath(previousPath);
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
    void listAnItemReturnsWhenDescriptionReachesEOF() {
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
    void addNewRentalShowsSingularDay() throws Exception {
        seedTestData();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        userService.register("renter", "password");
        userService.login("renter", "password");

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n")) {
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
    void addNewRentalReturnsWhenDurationReachesEOF() throws Exception {
        seedTestData();
        userService.register("renter", "password");
        userService.login("renter", "password");
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsReturnsAtEOF() throws Exception {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ItemDetails page = new ItemDetails("item-details", "Item details", 1, itemService, userService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsDelistsStatusChange() throws Exception {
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
    void rentalDetailsReturnsAtEOF() throws Exception {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void rentalDetailsReturnsRentedItem() throws Exception {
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
    void rentalDetailsBackLeavesRentalActive() throws Exception {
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
    void itemDetailsRejectsRelistingWhileRented() throws Exception {
        seedTestData();
        itemRepository.updateStatus(2, ItemStatus.RENTED, ItemStatus.UNLISTED);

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
    void itemDetailsHandlesItemAlreadyDelisted() throws Exception {
        seedTestData();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n2\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                ItemDetails page = new ItemDetails("item-details", "Item details", 1, itemService, userService, input, scanner);

                itemRepository.updateStatus(1, ItemStatus.AVAILABLE, ItemStatus.UNLISTED);
                assertDoesNotThrow(page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Cannot delist from: UNLISTED"));
    }

    @Test
    void itemListRejectsLoadingWithoutOwner() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleUI ui = new ConsoleUI(
                    itemService, userService, rentalService
            );
            ConsoleInput input = new ConsoleInput(scanner);

            ItemList page = new ItemList(
                    "inventory",
                    "My inventory",
                    ui,
                    itemService,
                    userService,
                    rentalService,
                    input,
                    scanner
            );

            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    page::show
            );

            assertEquals("owner.not_found", error.getError());
        }
    }

    @Test
    void mainMenuContinuesAfterBusinessFailure() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput =
                     new PrintStream(output, true, StandardCharsets.UTF_8);
             Scanner scanner = new Scanner("2\n5\n")) {
            System.setOut(capturedOutput);

            ConsoleUI ui = new ConsoleUI(
                    itemService, userService, rentalService
            );
            MainMenu page = new MainMenu(
                    "main-menu",
                    "Rental tracker",
                    ui,
                    new ConsoleInput(scanner),
                    scanner
            );

            assertDoesNotThrow(page::show);
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);
        String header = "=== Rental tracker ===";

        assertTrue(printed.contains(
                "Create an owner account before managing items"
        ));

        int firstMenu = printed.indexOf(header);
        int secondMenu = printed.indexOf(
                header, firstMenu + header.length()
        );

        assertTrue(firstMenu >= 0);
        assertTrue(secondMenu > firstMenu,
                "Menu should reappear after the business failure");
    }

    @Test
    void mainMenuHandlesUnknownList() throws Exception {
        seedTestData();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput =
                     new PrintStream(output, true, StandardCharsets.UTF_8);
             Scanner scanner = new Scanner("2\n5\n")) {
            System.setOut(capturedOutput);

            ConsoleInput input = new ConsoleInput(scanner);

            ConsoleUI ui = new ConsoleUI(
                    itemService, userService, rentalService
            ) {
                @Override
                public void showInventory()
                        throws BusinessException,
                        RepositoryException,
                        InfrastructureException {
                    ItemList page = new ItemList(
                            "invalid-list",
                            "Invalid list",
                            this,
                            itemService,
                            userService,
                            rentalService,
                            input,
                            scanner
                    );
                    page.show();
                }
            };

            MainMenu page = new MainMenu(
                    "main-menu",
                    "Rental tracker",
                    ui,
                    input,
                    scanner
            );

            assertDoesNotThrow(page::show);
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);
        String header = "=== Rental tracker ===";

        assertTrue(printed.contains("No such list: invalid-list"));

        int firstMenu = printed.indexOf(header);
        int secondMenu = printed.indexOf(
                header, firstMenu + header.length()
        );

        assertTrue(firstMenu >= 0);
        assertTrue(secondMenu > firstMenu,
                "Menu should reappear after the unknown-list failure");
    }

    @Test
    void listAnItemLogsAndPropagatesServiceValidationFailure() throws Exception {
        InvalidInputException expected = new InvalidInputException(
                "Item name must not be blank",
                "name",
                "name.blank"
        );

        ItemService rejectingService =
                new ItemService(itemRepository, userService) {
                    @Override
                    public Item createItem(
                            String name,
                            String description,
                            float costPerDay
                    ) throws BusinessException {
                        throw expected;
                    }
                };

        String previousPath = System.getProperty("rental.log.path");
        Path log = tempDir.resolve("item-validation.log");
        System.setProperty("rental.log.path", log.toString());
        try (Scanner scanner = new Scanner("Drill\nCordless drill\n5\n")) {
            ListAnItem page = new ListAnItem(
                    "list-an-item",
                    "List an item",
                    rejectingService,
                    new ConsoleInput(scanner),
                    scanner
            );

            InvalidInputException actual = assertThrows(
                    InvalidInputException.class,
                    page::show
            );

            assertSame(expected, actual);
            String entry = Files.readString(log);
            assertTrue(entry.contains("WARN | validation.failed"));
            assertTrue(entry.contains("entity=Item field=name error=name.blank"));
        } finally {
            restoreLogPath(previousPath);
        }
    }

    @Test
    void listAnItemRejectsMissingOwner() throws Exception {
        // The database from setUp() has no owner.
        try (Scanner scanner = new Scanner("Drill\nCordless drill\n5\n")) {
            ListAnItem page = new ListAnItem(
                    "list-an-item",
                    "List an item",
                    itemService,
                    new ConsoleInput(scanner),
                    scanner
            );

            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    page::show
            );

            assertEquals("owner.not_found", error.getError());
        }

        try (Statement statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT COUNT(*) FROM listed_items"
             )) {
            assertTrue(result.next());
            assertEquals(0, result.getInt(1));
        }
    }

    @Test
    void listAnItemPropagatesRepositoryFailure() throws Exception {
        userService.register("liisa", "password");
        userService.login("liisa", "password");
        connection.close();

        try (Scanner scanner = new Scanner("Drill\nCordless drill\n5\n")) {
            ListAnItem page = new ListAnItem(
                    "list-an-item",
                    "List an item",
                    itemService,
                    new ConsoleInput(scanner),
                    scanner
            );

            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    page::show
            );

            assertEquals("db.sql_error", error.getError());
            assertNotNull(error.getCause());
        }
    }

    @Test
    void itemDetailsRejectsMissingOwnerDuringConstruction() {
        try (Scanner scanner = new Scanner("")) {
            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    () -> new ItemDetails(
                            "item-details", "Item details", 1,
                            itemService, userService,
                            new ConsoleInput(scanner), scanner
                    )
            );

            assertEquals("owner.not_found", error.getError());
        }
    }

    @Test
    void itemDetailsPropagatesRepositoryFailureDuringConstruction()
            throws Exception {
        userService.register("liisa", "password");
        userService.login("liisa", "password");
        connection.close();

        try (Scanner scanner = new Scanner("")) {
            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    () -> new ItemDetails(
                            "item-details", "Item details", 1,
                            itemService, userService,
                            new ConsoleInput(scanner), scanner
                    )
            );

            assertEquals("db.sql_error", error.getError());
        }
    }

    @Test
    void itemDetailsHandlesDelistAndRefreshRepositoryFailures()
            throws Exception {
        assertItemDetailsHandlesClosedConnection(ItemStatus.AVAILABLE);
    }

    @Test
    void itemDetailsHandlesRelistAndRefreshRepositoryFailures()
            throws Exception {
        assertItemDetailsHandlesClosedConnection(ItemStatus.UNLISTED);
    }

    private void assertItemDetailsHandlesClosedConnection(ItemStatus status)
            throws Exception {
        int ownerId = userService.register("liisa", "password").id();
        userService.login("liisa", "password");
        Item item = itemRepository.create(
                ownerId, "Drill", "Cordless drill", 5, status
        );

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput =
                     new PrintStream(output, true, StandardCharsets.UTF_8);
             Scanner scanner = new Scanner("1\n")) {
            System.setOut(capturedOutput);

            ItemDetails page = new ItemDetails(
                    "item-details", "Item details", item.itemId(),
                    itemService, userService,
                    new ConsoleInput(scanner), scanner
            );

            connection.close();

            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    page::show
            );

            assertEquals("db.sql_error", error.getError());
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Could not find item by id"));
        assertFalse(printed.contains("Drill relisted"));
        assertFalse(printed.contains("Drill delisted"));
    }

    @Test
    void itemDetailsPropagatesBusinessFailureDuringRefresh()
            throws Exception {
        int ownerId = userRepository.create("liisa", new PasswordHasher().hash("password")).id();
        userService.login("liisa", "password");
        Item item = itemRepository.create(
                ownerId, "Drill", "Cordless drill",
                5, ItemStatus.AVAILABLE
        );

        IllegalActionException expected = new IllegalActionException(
                "Item not found: " + item.itemId(),
                "item.not_found"
        );

        ItemService refreshFailingService =
                new ItemService(itemRepository, userService) {
                    private boolean actionCompleted;

                    @Override
                    public Item delistItem(int itemId)
                            throws BusinessException,
                            RepositoryException,
                            InfrastructureException {
                        Item result = super.delistItem(itemId);
                        actionCompleted = true;
                        return result;
                    }

                    @Override
                    public Item getOwnedItemById(int itemId)
                            throws BusinessException, RepositoryException {
                        if (actionCompleted) {
                            throw expected;
                        }
                        return super.getOwnedItemById(itemId);
                    }
                };

        try (Scanner scanner = new Scanner("1\n")) {
            ItemDetails page = new ItemDetails(
                    "item-details", "Item details", item.itemId(),
                    refreshFailingService, userService,
                    new ConsoleInput(scanner), scanner
            );

            IllegalActionException actual = assertThrows(
                    IllegalActionException.class,
                    page::show
            );

            assertSame(expected, actual);
        }

        try (var statement = connection.prepareStatement(
                "SELECT status FROM listed_items WHERE item_id = ?"
        )) {
            statement.setInt(1, item.itemId());

            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("unlisted", result.getString("status"));
            }
        }
    }

    @Test
    void addNewRentalRejectsMissingOwnerDuringConstruction() {
        try (Scanner scanner = new Scanner("")) {
            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    () -> new AddNewRental(
                            "add-new-rental", "Add new rental", 1,
                            itemService, userService, rentalService,
                            new ConsoleInput(scanner), scanner
                    )
            );

            assertEquals("owner.not_found", error.getError());
        }
    }

    @Test
    void addNewRentalPropagatesRepositoryFailureDuringConstruction()
            throws Exception {
        userService.register("liisa", "password");
        userService.login("liisa", "password");
        connection.close();

        try (Scanner scanner = new Scanner("")) {
            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    () -> new AddNewRental(
                            "add-new-rental", "Add new rental", 1,
                            itemService, userService, rentalService,
                            new ConsoleInput(scanner), scanner
                    )
            );

            assertEquals("db.sql_error", error.getError());
        }
    }

    @Test
    void addNewRentalRejectsUnlistedItem() throws Exception {
        int ownerId = userService.register("liisa", "password").id();
        userService.login("liisa", "password");
        Item item = itemRepository.create(
                ownerId, "Drill", "Cordless drill",
                5, ItemStatus.UNLISTED
        );
        userService.register("renter", "password");
        userService.login("renter", "password");

        try (Scanner scanner = new Scanner("")) {

            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    () -> {
                        AddNewRental page = new AddNewRental(
                                "add-new-rental", "Add new rental", item.itemId(),
                                itemService, userService, rentalService,
                                new ConsoleInput(scanner), scanner
                        );
                    }
            );

            assertEquals("item.not_available", error.getError());
        }

        try (Statement statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT COUNT(*) FROM rentals"
             )) {
            assertTrue(result.next());
            assertEquals(0, result.getInt(1));
        }
    }

    @Test
    void addNewRentalLogsRepositoryFailureDuringSubmission() throws Exception {
        int ownerId = userService.register("liisa", "password").id();
        Item item = itemRepository.create(ownerId, "Drill", "Cordless drill", 5, ItemStatus.AVAILABLE);
        userService.register("renter", "password");
        userService.login("renter", "password");
        String previousPath = System.getProperty("rental.log.path");
        Path log = tempDir.resolve("submission.log");
        try (Scanner scanner = new Scanner("2\n")) {
            System.setProperty("rental.log.path", log.toString());
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", item.itemId(),
                    itemService, userService, rentalService, new ConsoleInput(scanner), scanner);
            connection.close();
            RepositoryException error = assertThrows(RepositoryException.class, page::show);
            assertEquals("db.sql_error", error.getError());
            assertNotNull(error.getCause());
            String entry = Files.readString(log);
            assertTrue(entry.contains("ERROR | db.query"));
            assertTrue(entry.contains("op=rental_form.submit"));
            assertTrue(entry.contains("item_id=" + item.itemId()));
            assertTrue(entry.contains("error=db.sql_error"));
        } finally {
            restoreLogPath(previousPath);
        }
    }

    @Test
    void addNewRentalLogsRejectionWhenItemIsDelistedAfterOpeningForm() throws Exception {
        int ownerId = userService.register("liisa", "password").id();
        Item item = itemRepository.create(ownerId, "Drill", "Cordless drill", 5, ItemStatus.AVAILABLE);
        userService.register("renter", "password");
        userService.login("renter", "password");
        String previousPath = System.getProperty("rental.log.path");
        Path log = tempDir.resolve("rejected-rental.log");
        try (Scanner scanner = new Scanner("2\n")) {
            System.setProperty("rental.log.path", log.toString());
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", item.itemId(),
                    itemService, userService, rentalService, new ConsoleInput(scanner), scanner);
            itemRepository.updateStatus(item.itemId(), ItemStatus.AVAILABLE, ItemStatus.UNLISTED);
            IllegalActionException error = assertThrows(IllegalActionException.class, page::show);
            assertEquals("item.not_available", error.getError());
            String entry = Files.readString(log);
            assertTrue(entry.contains("WARN | rental.record_rejected"));
            assertTrue(entry.contains("item_id=" + item.itemId()));
            assertTrue(entry.contains("error=item.not_available"));
            try (Statement statement = connection.createStatement();
                 var result = statement.executeQuery("SELECT COUNT(*) FROM rentals")) {
                assertTrue(result.next());
                assertEquals(0, result.getInt(1));
            }
        } finally {
            restoreLogPath(previousPath);
        }
    }

    @Test
    void loginReturnsWithoutAuthenticatingWhenUsernameReachesEof() throws Exception {
        try (Scanner scanner = new Scanner("1\n")) {
            Login page = new Login("login", "Login", userService,
                    new ConsoleInput(scanner, prompt -> { fail("Password must not be requested"); return null; }), scanner);
            assertDoesNotThrow(page::show);
            assertTrue(userService.getCurrentUser().isEmpty());
        }
    }

    @Test
    void addNewRentalPropagatesDurationValidationFailure()
            throws Exception {
        assertRentalServiceValidationFailure("duration.not_positive");
    }

    private void assertRentalServiceValidationFailure(String errorCode)
            throws Exception {
        int ownerId = userService.register("liisa", "password").id();
        userService.login("liisa", "password");
        Item item = itemRepository.create(
                ownerId, "Drill", "Cordless drill",
                5, ItemStatus.AVAILABLE
        );

        InvalidInputException expected = new InvalidInputException(
                "Invalid rental input", "duration", errorCode
        );

        RentalService rejectingService = new RentalService(
                itemRepository, rentalRepository, userService, itemService
        ) {
            @Override
            public Rental recordRental(
                    int itemId,
                    int durationDays
            ) throws BusinessException {
                throw expected;
            }
        };

        String previousPath = System.getProperty("rental.log.path");
        Path log = tempDir.resolve("rental-validation.log");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        userService.register("other_user", "password");
        userService.login("other_user", "password");

        try (PrintStream capturedOutput =
                     new PrintStream(output, true, StandardCharsets.UTF_8);
             Scanner scanner = new Scanner("2\n")) {
            System.setOut(capturedOutput);
            System.setProperty("rental.log.path", log.toString());

            AddNewRental page = new AddNewRental(
                    "add-new-rental", "Add new rental", item.itemId(),
                    itemService, userService, rejectingService,
                    new ConsoleInput(scanner), scanner
            );

            InvalidInputException actual = assertThrows(
                    InvalidInputException.class,
                    page::show
            );

            assertSame(expected, actual);
            String entry = Files.readString(log);
            assertTrue(entry.contains("WARN | validation.failed"));
            assertTrue(entry.contains("entity=Rental field=duration"));
            assertTrue(entry.contains("error=" + errorCode));
        } finally {
            System.setOut(originalOutput);
            restoreLogPath(previousPath);
        }

        assertFalse(
                output.toString(StandardCharsets.UTF_8)
                        .contains("rented for")
        );
    }

    @Test
    void rentalDetailsRejectsMissingRentalDuringConstruction()
            throws Exception {
        userService.register("liisa", "password");
        userService.login("liisa", "password");

        try (Scanner scanner = new Scanner("")) {
            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    () -> new RentalDetails(
                            "rental-details", "Rental details", 999,
                            itemService, userService, rentalService,
                            new ConsoleInput(scanner), scanner
                    )
            );

            assertEquals("rental.not_found", error.getError());
        }
    }

    @Test
    void rentalDetailsPropagatesRepositoryFailureDuringConstruction()
            throws Exception {
        userService.register("liisa", "password");
        userService.login("liisa", "password");
        connection.close();

        try (Scanner scanner = new Scanner("")) {
            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    () -> new RentalDetails(
                            "rental-details", "Rental details", 1,
                            itemService, userService, rentalService,
                            new ConsoleInput(scanner), scanner
                    )
            );

            assertEquals("db.sql_error", error.getError());
            assertNotNull(error.getCause());
        }
    }

    @Test
    void rentalDetailsRejectsReturnAlreadyConfirmed()
            throws Exception {
        seedTestData();

        try (Scanner scanner = new Scanner("1\n")) {
            RentalDetails page = new RentalDetails(
                    "rental-details", "Rental details", 1,
                    itemService, userService, rentalService,
                    new ConsoleInput(scanner), scanner
            );

            // The rental changes after the page loads.
            rentalService.confirmReturn(1);

            IllegalActionException error = assertThrows(
                    IllegalActionException.class,
                    page::show
            );

            assertEquals("rental.already_closed", error.getError());
        }

        try (Statement statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT status, returned_at FROM rentals WHERE rental_id = 1"
             )) {
            assertTrue(result.next());
            assertEquals("closed", result.getString("status"));
            assertNotNull(result.getString("returned_at"));
        }
    }

    @Test
    void rentalDetailsPropagatesRepositoryFailureDuringReturn()
            throws Exception {
        seedTestData();

        try (Scanner scanner = new Scanner("1\n")) {
            RentalDetails page = new RentalDetails(
                    "rental-details", "Rental details", 1,
                    itemService, userService, rentalService,
                    new ConsoleInput(scanner), scanner
            );

            // Construction succeeds; the return operation then fails.
            connection.close();

            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    page::show
            );

            assertEquals("db.sql_error", error.getError());
            assertNotNull(error.getCause());
        }
    }

    @Test
    void loginPropagatesRepositoryFailure() throws Exception {
        connection.close();

        try (Scanner scanner = new Scanner("1\nliisa\n")) {
            Login page = new Login(
                    "login", "Login",
                    userService,
                    new ConsoleInput(scanner, prompt -> "password".toCharArray()),
                    scanner
            );

            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    page::show
            );

            assertEquals("db.sql_error", error.getError());
            assertNotNull(error.getCause());
        }
    }

    @Test
    void consoleUIPropagatesAuthenticationDatabaseFailure() throws Exception {
        String previousPath = System.getProperty("rental.log.path");
        InputStream previousInput = System.in;
        Path logPath = tempDir.resolve("authentication-failure.log");

        try {
            System.setProperty("rental.log.path", logPath.toString());
            System.setIn(new ByteArrayInputStream(
                    "1\nliisa\n".getBytes(StandardCharsets.UTF_8)
            ));
            connection.close();

            ConsoleUI ui = new ConsoleUI(
                    itemService,
                    userService,
                    rentalService,
                    prompt -> "password".toCharArray()
            );

            RepositoryException error = assertThrows(
                    RepositoryException.class,
                    ui::run
            );

            assertEquals("db.sql_error", error.getError());
            assertNotNull(error.getCause());
            assertTrue(userService.getCurrentUser().isEmpty());

            String log = Files.readString(logPath);
            assertTrue(log.contains("ERROR"));
            assertTrue(log.contains("db.query"));
            assertTrue(log.contains("op=session.authenticate"));
            assertTrue(log.contains("error=db.sql_error"));
        } finally {
            System.setIn(previousInput);
            restoreLogPath(previousPath);
        }
    }

    @Test
    void consoleUIPreservesAuthenticationFailureWhenLoggingFails()
            throws Exception {
        String previousPath = System.getProperty("rental.log.path");
        InputStream previousInput = System.in;
        Path blockedParent = tempDir.resolve("not-a-directory");
        Files.writeString(blockedParent, "blocked");

        try {
            System.setProperty(
                    "rental.log.path",
                    blockedParent.resolve("app.log").toString()
            );
            System.setIn(new ByteArrayInputStream(
                    "1\nliisa\n".getBytes(StandardCharsets.UTF_8)
            ));
            connection.close();

            ConsoleUI ui = new ConsoleUI(
                    itemService,
                    userService,
                    rentalService,
                    prompt -> "password".toCharArray()
            );

            InfrastructureException error = assertThrows(
                    InfrastructureException.class,
                    ui::run
            );

            assertNotNull(error.getCause());
            assertEquals(1, error.getSuppressed().length);

            RepositoryException databaseError = assertInstanceOf(
                    RepositoryException.class,
                    error.getSuppressed()[0]
            );

            assertEquals("db.sql_error", databaseError.getError());
            assertNotNull(databaseError.getCause());
            assertTrue(userService.getCurrentUser().isEmpty());
        } finally {
            System.setIn(previousInput);
            restoreLogPath(previousPath);
        }
    }

    private static void restoreLogPath(String previousPath) {
        if (previousPath == null) {
            System.clearProperty("rental.log.path");
        } else {
            System.setProperty("rental.log.path", previousPath);
        }
    }

    @Test
    void validatedInputLogsFailureAndRetries() throws Exception {
        String previousPath = System.getProperty("rental.log.path");
        Path logPath = tempDir.resolve("validation.log");

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try {
            System.setProperty("rental.log.path", logPath.toString());

            try (PrintStream capturedOutput =
                         new PrintStream(output, true, StandardCharsets.UTF_8);
                 Scanner scanner = new Scanner("\nDrill\n")) {
                System.setOut(capturedOutput);

                ConsoleInput input = new ConsoleInput(scanner);

                String result = ValidatedInput.ask(
                        () -> input.askString("Name"),
                        domain.ItemValidator::validateName,
                        "Item"
                );

                assertEquals("Drill", result);
            }

            String printed = output.toString(StandardCharsets.UTF_8);
            assertTrue(printed.contains("Item name must not be blank"));

            var lines = Files.readAllLines(logPath);
            assertEquals(1, lines.size());

            String entry = lines.get(0);
            assertTrue(entry.contains("WARN"));
            assertTrue(entry.contains("validation.failed"));
            assertTrue(entry.contains("entity=Item"));
            assertTrue(entry.contains("field=name"));
            assertTrue(entry.contains("error=name.blank"));
        } finally {
            System.setOut(originalOutput);
            restoreLogPath(previousPath);
        }
    }
    @Test
    void browsingLogsMissingOwnerAndOwnerQueryFailure() throws Exception {
        User owner = userRepository.create("owner", null);
        itemRepository.create(owner.id(), "Drill", "Tool", 5, ItemStatus.AVAILABLE);
        userService.register("renter", "password");
        userService.login("renter", "password");
        String previousPath = System.getProperty("rental.log.path");
        try {
            for (boolean dropTable : new boolean[]{false, true}) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys=OFF");
                    statement.execute(dropTable ? "DROP TABLE users" : "DELETE FROM users WHERE id=" + owner.id());
                }
                Path log = tempDir.resolve(dropTable ? "owner-query.log" : "owner-missing.log");
                System.setProperty("rental.log.path", log.toString());
                try (Scanner scanner = new Scanner("")) {
                    ItemList page = new ItemList("record-rental", "Browse listings",
                            new ConsoleUI(itemService, userService, rentalService),
                            itemService, userService, rentalService, new ConsoleInput(scanner), scanner);
                    if (dropTable) {
                        RepositoryException error = assertThrows(RepositoryException.class, page::show);
                        assertEquals("db.sql_error", error.getError());
                    } else {
                        UserNotFoundException error = assertThrows(UserNotFoundException.class, page::show);
                        assertEquals("user.not_found", error.getError());
                    }
                }
                String entry = Files.readString(log);
                assertTrue(entry.contains(dropTable ? "ERROR | db.query" : "WARN | items.cannot_load"));
                assertTrue(entry.contains("list=record-rental"));
                assertTrue(entry.contains(dropTable ? "error=db.sql_error" : "error=user.not_found"));
            }
        } finally {
            restoreLogPath(previousPath);
        }
    }

    @Test
    void authenticationRejectionsLogCodesWithoutPasswordsOrHashes() throws Exception {
        String secret = "private-test-secret";
        User user = userService.register("liisa", secret);
        String previousPath = System.getProperty("rental.log.path");
        Path log = tempDir.resolve("auth.log");
        try (Scanner scanner = new Scanner("1\nliisa\n2\nliisa\n")) {
            System.setProperty("rental.log.path", log.toString());
            Login page = new Login("login", "Login", userService,
                    new ConsoleInput(scanner, prompt -> "wrong-private-secret".toCharArray()), scanner);
            page.show();
            var entries = Files.readAllLines(log);
            assertEquals(2, entries.size());
            assertTrue(entries.stream().allMatch(line -> line.contains("WARN | auth.rejected")));
            assertTrue(entries.get(0).contains("error=user.invalid_credentials"));
            assertTrue(entries.get(1).contains("error=user.username_taken"));
            String contents = Files.readString(log);
            assertFalse(contents.contains(secret));
            assertFalse(contents.contains("wrong-private-secret"));
            assertFalse(contents.contains(user.password()));
            assertTrue(userService.getCurrentUser().isEmpty());
        } finally {
            restoreLogPath(previousPath);
        }
    }

}
