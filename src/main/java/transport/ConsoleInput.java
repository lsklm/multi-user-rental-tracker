package transport;

import domain.LogLine;
import domain.Severity;
import exceptions.InfrastructureException;
import infrastructure.Logger;

import java.util.Scanner;

import static transport.ConsoleUI.RED;
import static transport.ConsoleUI.RESET;

public class ConsoleInput implements AutoCloseable {
    private final Scanner scanner;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
    }

    public String askString(String requiredValue) {
        System.out.print(requiredValue + ": ");
        if (!scanner.hasNextLine()) return null;

        return scanner.nextLine();
    }

    public Integer askInt(int max) throws InfrastructureException {
        while (true) {
            if (!scanner.hasNextLine()) return null;

            try {
                int userInput = Integer.parseInt(scanner.nextLine());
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
            if (!scanner.hasNextLine()) return null;

            try {
                return Integer.parseInt(scanner.nextLine());
            } catch (NumberFormatException e) {}
            System.out.println(RED + "Insert an integer." + RESET);
            Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "field=" + field + " error=input.not_an_int"));
        }
    }

    public Float askFloat(String requiredValue, String field) throws InfrastructureException {
        while (true) {
            System.out.print(requiredValue + ": ");
            if (!scanner.hasNextLine()) return null;

            try {
                return Float.parseFloat(scanner.nextLine());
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
