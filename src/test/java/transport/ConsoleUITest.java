package transport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import transport.pages.AddNewRental;
import transport.pages.ItemDetails;
import transport.pages.ListAnItem;
import transport.pages.RentalDetails;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConsoleUITest {
    Connection connection;
    Path databasePath;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        this.databasePath = tempDir.resolve("test.db");
        connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE,
                        password TEXT DEFAULT NULL,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
                    
                    CREATE TABLE IF NOT EXISTS listed_items (
                        item_id INTEGER PRIMARY KEY,
                        owner_id INTEGER NOT NULL REFERENCES users (id),
                        item_name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        cost_per_day REAL NOT NULL CHECK (cost_per_day > 0),
                        status TEXT NOT NULL CHECK (status IN ('available', 'rented', 'unlisted')),
                        created_at TEXT DEFAULT CURRENT_TIMESTAMP);
                    
                    CREATE TABLE IF NOT EXISTS rentals (
                        rental_id INTEGER PRIMARY KEY,
                        item_id INTEGER NOT NULL REFERENCES listed_items (item_id),
                        renter_id INTEGER NOT NULL REFERENCES users (id),
                        start_time TEXT DEFAULT CURRENT_TIMESTAMP,
                        end_time TEXT NOT NULL,
                        returned_at TEXT DEFAULT NULL,
                        status TEXT NOT NULL CHECK (status IN ('active', 'closed')));
                    
                    
                    """);
        }
    }

    @Test
    void showsLoginOnFirstLaunch(){
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setIn(new ByteArrayInputStream(("siim\n5\n").getBytes(StandardCharsets.UTF_8)));
                ConsoleUI ui = new ConsoleUI(connection);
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
        InputStream originalInput = System.in;
        try {
            System.setIn(new ByteArrayInputStream(new byte[0]));
            ConsoleUI ui = new ConsoleUI(connection);

            assertDoesNotThrow(ui::showLogin);
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void showsMainMenu() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        InputStream originalInput = System.in;

        try {
            try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
                System.setOut(capturedOutput);
                System.setIn(new ByteArrayInputStream(("siim\n1\ntest\ntest\n5.53\n2\n1\n2\n7\n3\n1\nsiim\n3\n7\n4\n1\n2\n7\n5\n").getBytes(StandardCharsets.UTF_8)));

                ConsoleUI ui = new ConsoleUI(connection);
                ui.run();
            } finally {
                System.setOut(originalOutput);
            }

            String printed = output.toString(StandardCharsets.UTF_8);

            assertTrue(printed.contains("Welcome to Rental tracker login!"));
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
            ConsoleUI ui = new ConsoleUI(connection);

            assertDoesNotThrow(ui::showMainMenu);
        } finally {
            System.setIn(originalInput);
        }
    }

    @Test
    void listAnItemReturnsWhenNameReachesEOF() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem("list-an-item", "List an item", input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void listAnItemReturnsWhenDescriptionReachesEOF() {
        try (Scanner scanner = new Scanner("Ladder\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem("list-an-item", "List an item", input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void listAnItemReturnsWhenCostPerDayReachesEOF() {
        try (Scanner scanner = new Scanner("Ladder\nWooden ladder\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ListAnItem page = new ListAnItem("list-an-item", "List an item", input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void addNewRentalReturnsWhenNameReachesEOF() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void addNewRentalReturnsWhenDurationReachesEOF() {
        try (Scanner scanner = new Scanner("siim\n")) {
            ConsoleInput input = new ConsoleInput(scanner);
            AddNewRental page = new AddNewRental("add-new-rental", "Add new rental", 1, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsReturnsAtEOF() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            ItemDetails page = new ItemDetails("item-details", "Item details", 1, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void itemDetailsDelistsAvailableItemRelistUnavailableItem() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n1\n2\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                ItemDetails page = new ItemDetails("item-details", "Item details", 1, input, scanner);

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
    void rentalDetailsReturnsAtEOF() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, input, scanner);

            assertDoesNotThrow(page::show);
        }
    }

    @Test
    void rentalDetailsReturnsRentedItem() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);
            try (Scanner scanner = new Scanner("1\n2\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                RentalDetails page = new RentalDetails("rental-details", "Rental details", 1, input, scanner);

                assertDoesNotThrow(page::show);
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Returned"));
    }
}
