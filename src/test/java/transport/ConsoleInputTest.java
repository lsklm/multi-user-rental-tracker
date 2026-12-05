package transport;

import exceptions.InfrastructureException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

public class ConsoleInputTest {
    @TempDir
    Path tempDir;
    private Path logPath;
    private String previousLogPath;

    @BeforeEach
    void useTemporaryLog() {
        previousLogPath = System.getProperty("rental.log.path");
        logPath = tempDir.resolve("input.log");
        System.setProperty("rental.log.path", logPath.toString());
    }

    @AfterEach
    void restoreLogPath() {
        if (previousLogPath == null) {
            System.clearProperty("rental.log.path");
        } else {
            System.setProperty("rental.log.path", previousLogPath);
        }
    }

    private void assertRejectionLogs(String field, String... errors) throws IOException {
        List<String> lines = Files.readAllLines(logPath);
        assertEquals(errors.length, lines.size(), "One log entry per rejection");
        for (int i = 0; i < errors.length; i++) {
            String[] parts = lines.get(i).split(java.util.regex.Pattern.quote(" | "), 4);
            assertEquals(4, parts.length);
            assertEquals("WARN", parts[1]);
            assertEquals("validation.failed", parts[2]);
            assertEquals("field=" + field + " error=" + errors[i], parts[3]);
        }
    }

    @Test
    void askStringReturnsWhitespaceOnly() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        String result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner("  \nValid input")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askString("Test");
            }
        } finally {
            System.setOut(originalOutput);
        }

        assertEquals("  ", result);
    }

    @Test
    void askStringReturnsBlank() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        String result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner("\nValid input")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askString("Test");
            }
        } finally {
            System.setOut(originalOutput);
        }

        assertEquals("", result);
    }

    @Test
    void askStringReturnsNullAtEndOfInput() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askString("Test"));
        }
    }

    @Test
    void askIntRetriesOnInvalidInput() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        int result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner(" \nInvalid input\n1\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askInt("Test", "duration");
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert an integer."));
        assertEquals(1, result);
        assertRejectionLogs("duration", "input.not_an_int", "input.not_an_int");
    }

    @Test
    void askIntReturnsNullAtEndOfInput() throws InfrastructureException {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askInt("Test", "duration"));
        }
    }

    @Test
    void askIntWithMaxRetriesOnInvalidInput() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        int result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner(" \nInvalid input\n0\n-1\n6\n5\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askInt(5);
            }

        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert an integer from 1 to 5:"));
        assertEquals(5, result);
        assertRejectionLogs("menu_choice",
                "input.not_an_int", "input.not_an_int",
                "input.not_in_range", "input.not_in_range", "input.not_in_range");
    }

    @Test
    void askIntWithMaxReturnsNullAtEndOfInput() throws InfrastructureException {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askInt(5));
        }
    }

    @Test
    void askFloatRetriesOnInvalidInput() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        float result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner(" \nInvalid input\n1.32\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askFloat("Test", "cost");
            }

        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert a decimal."));
        assertEquals(1.32F, result);
        assertRejectionLogs("cost", "input.not_a_decimal", "input.not_a_decimal");
    }

    @Test
    void askFloatReturnsNullAtEndOfInput() throws InfrastructureException {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askFloat("Test", "cost"));
        }
    }

    @Test
    void askFloatRetriesOnInvalidTextThenReturnsNaN() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        float result;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner("text\nNaN\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askFloat("Test", "cost");
            }

        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert a decimal."));
        assertTrue(Float.isNaN(result));
        assertRejectionLogs("cost", "input.not_a_decimal");
    }

    @Test
    void closeClosesScanner() throws Exception {
        Scanner scanner = new Scanner("test");
        ConsoleInput input = new ConsoleInput(scanner);

        input.close();

        assertThrows(IllegalStateException.class, scanner::hasNextLine);
    }
}
