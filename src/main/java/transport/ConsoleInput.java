package transport;

import java.io.Console;
import java.util.Arrays;
import domain.LogLine;
import domain.Severity;
import exceptions.InfrastructureException;
import infrastructure.Logger;

import java.util.Scanner;
import java.util.function.Function;

import static transport.ConsoleUI.RED;
import static transport.ConsoleUI.RESET;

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
        System.out.print(requiredValue + ": ");
        if (!scanner.hasNextLine()) return null;

        return scanner.nextLine();
    }

    public Integer askInt(int max) throws InfrastructureException {
        while (true) {
            String line = readLine();
            if (line == null) return null;

            try {
                int userInput = Integer.parseInt(line);
                if (userInput > 0 && userInput <= max) {
                    return userInput;
                } else {
                    Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "field=menu_choice error=input.not_in_range"));
                }
            } catch (NumberFormatException e) {
                Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "field=menu_choice error=input.not_an_int"));
            }
            System.out.print(RED + "Insert an integer from 1 to " + max + ": " + RESET);
        }
    }

    public Integer askInt(String requiredValue, String field) throws InfrastructureException {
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
            System.out.println(RED + "Insert an integer." + RESET);
            Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "field=" + field + " error=input.not_an_int"));
        }
    }

    public Float askFloat(String requiredValue, String field) throws InfrastructureException {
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
            System.out.println(RED + "Insert a decimal." + RESET);
            Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "field=" + field + " error=input.not_a_decimal"));
        }
    }

    @Override
    public void close() throws Exception {
        scanner.close();
    }
}
