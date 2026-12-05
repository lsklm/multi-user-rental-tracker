package transport;

import java.io.Console;
import java.util.Arrays;
import java.util.Scanner;
import java.util.function.Function;

public class ConsoleInput implements AutoCloseable {
    private final Scanner scanner;
    private final Console console;
    private final Function<String, char[]> passwordReader;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
        this.console = System.console();
        this.passwordReader = console == null ? null : console::readPassword;
    }

    public ConsoleInput(Scanner scanner, Function<String, char[]> passwordReader) {
        this.scanner = scanner;
        this.console = null;
        this.passwordReader = passwordReader;
    }

    private String readLine() {
        if (console != null) return console.readLine();
        return scanner.hasNextLine() ? scanner.nextLine() : null;
    }

    public String askPassword() {
        if (passwordReader == null) {
            throw new IllegalStateException("Password entry requires an interactive console.");
        }
        char[] password = passwordReader.apply("Password: ");
        if (password == null) return null;
        try {
            return new String(password);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public String askString(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            String userInput = readLine();
            if (userInput == null) return null;
            if (userInput.isBlank()) {
                System.out.println(requiredValue + " cannot be empty.");
            } else {
                return userInput;
            }
        }
    }

    public Integer askInt(int max) {
        while (true) {
            String line = readLine();
            if (line == null) return null;

            try {
                int userInput = Integer.parseInt(line);
                if (userInput > 0 && userInput <= max) {
                    return userInput;
                }
            } catch (NumberFormatException e) {}
            System.out.print("Insert an integer from 1 to " + max + ": ");
        }
    }

    public Integer askInt(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            String line = readLine();
            if (line == null) return null;

            try {
                int userInput = Integer.parseInt(line);
                if (userInput > 0) {
                    return userInput;
                }
            } catch (NumberFormatException e) {}
            System.out.println("Insert a positive integer.");
        }
    }

    public Float askFloat(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            String line = readLine();
            if (line == null) return null;

            try {
                float userInput = Float.parseFloat(line);
                if (userInput > 0 && Float.isFinite(userInput)) {
                    return userInput;
                }
            } catch (NumberFormatException e) {}
            System.out.println(requiredValue + " must be a positive decimal number, e.g 5.39.");
        }
    }

    @Override
    public void close() throws Exception {
        scanner.close();
    }
}
