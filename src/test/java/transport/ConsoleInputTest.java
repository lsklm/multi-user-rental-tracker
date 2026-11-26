package transport;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

public class ConsoleInputTest {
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
    void askIntRetriesOnInvalidInput() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        int result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner(" \nInvalid input\n1\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askInt("Test");
            }
        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert an integer."));
        assertEquals(1, result);
    }

    @Test
    void askIntReturnsNullAtEndOfInput() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askInt("Test"));
        }
    }

    @Test
    void askIntWithMaxRetriesOnInvalidInput() {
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
    }

    @Test
    void askIntWithMaxReturnsNullAtEndOfInput() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askInt(5));
        }
    }

    @Test
    void askFloatRetriesOnInvalidInput() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        float result;
        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner(" \nInvalid input\n1.32\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askFloat("Test");
            }

        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert a decimal."));
        assertEquals(1.32F, result);
    }

    @Test
    void askFloatReturnsNullAtEndOfInput() {
        try (Scanner scanner = new Scanner("")) {
            ConsoleInput input = new ConsoleInput(scanner);
            assertNull(input.askFloat("Test"));
        }
    }

    @Test
    void askFloatRetriesOnInvalidTextThenReturnsNaN() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        float result;

        try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOutput);

            try (Scanner scanner = new Scanner("text\nNaN\n")) {
                ConsoleInput input = new ConsoleInput(scanner);
                result = input.askFloat("Test");
            }

        } finally {
            System.setOut(originalOutput);
        }

        String printed = output.toString(StandardCharsets.UTF_8);

        assertTrue(printed.contains("Insert a decimal."));
        assertTrue(Float.isNaN(result));
    }

    @Test
    void closeClosesScanner() throws Exception {
        Scanner scanner = new Scanner("test");
        ConsoleInput input = new ConsoleInput(scanner);

        input.close();

        assertThrows(IllegalStateException.class, scanner::hasNextLine);
    }
}
