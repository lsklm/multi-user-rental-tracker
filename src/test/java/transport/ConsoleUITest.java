package transport;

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
import java.sql.SQLException;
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
        this.rentalService = new RentalService(itemRepository, rentalRepository, userService);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (db != null) {
            db.close();
        }
    }

    void seedTestData() throws RepositoryException {
        User user1 = userRepository.create("liisa");
        User user2 = userRepository.create("meelis");
        User user3 = userRepository.create("marili");
        User user4 = userRepository.create("siim");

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
    void showsLoginOnFirstLaunch() throws BusinessException, UserNotFoundException, RepositoryException, InfrastructureException {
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
        userRepository.create("liisa");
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
    void showItemListInvalidList() throws RepositoryException {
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
    void showItemListReturnsAtEOF() throws RepositoryException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
            ConsoleInput input = new ConsoleInput(scanner);
            ItemList page = new ItemList("inventory", "My inventory", ui, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemListBackFromLast() throws RepositoryException {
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
    void addNewRentalShowsSingularDay() throws UserNotFoundException, BusinessException, RepositoryException, InfrastructureException {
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
    void addNewRentalReturnsWhenNameReachesEOF() throws UserNotFoundException, IllegalActionException, RepositoryException, InfrastructureException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void addNewRentalReturnsWhenDurationReachesEOF() throws UserNotFoundException, IllegalActionException, RepositoryException, InfrastructureException {
        seedTestData();
        try (Scanner scanner = new Scanner("siim\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsReturnsAtEOF() throws UserNotFoundException, IllegalActionException, RepositoryException, InfrastructureException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ItemDetails page = new ItemDetails("item-details", "Item details", 1, itemService, userService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsDelistsStatusChange() throws UserNotFoundException, IllegalActionException, RepositoryException, InfrastructureException {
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
    void rentalDetailsReturnsAtEOF() throws BusinessException, UserNotFoundException, RepositoryException, InfrastructureException {
        seedTestData();
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, itemService, userService, rentalService, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void rentalDetailsReturnsRentedItem() throws BusinessException, UserNotFoundException, RepositoryException, InfrastructureException {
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
    void rentalDetailsBackLeavesRentalActive() throws SQLException, UserNotFoundException, BusinessException, RepositoryException, InfrastructureException {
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
    void itemDetailsRejectsRelistingWhileRented() throws IllegalActionException, RepositoryException, UserNotFoundException, InfrastructureException {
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
    void itemDetailsHandlesItemAlreadyDelisted() throws UserNotFoundException, IllegalActionException, RepositoryException, InfrastructureException {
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
}
