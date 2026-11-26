package transport;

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

    public Integer askInt(int max) {
        while (true) {
            if (!scanner.hasNextLine()) return null;

            try {
                int userInput = Integer.parseInt(scanner.nextLine());
                if (userInput > 0 && userInput <= max) {
                    return userInput;
                }
            } catch (NumberFormatException e) {}
            System.out.print(RED + "Insert an integer from 1 to " + max + ": " + RESET);
        }
    }

    public Integer askInt(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            if (!scanner.hasNextLine()) return null;

            try {
                return Integer.parseInt(scanner.nextLine());
            } catch (NumberFormatException e) {}
            System.out.println(RED + "Insert an integer." + RESET);
        }
    }

    public Float askFloat(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            if (!scanner.hasNextLine()) return null;

            try {
                return Float.parseFloat(scanner.nextLine());
            } catch (NumberFormatException e) {}
            System.out.println(RED + "Insert a decimal." + RESET);
        }
    }

    @Override
    public void close() throws Exception {
        scanner.close();
    }
}
