package transport;

import java.util.Scanner;

public class ConsoleInput implements AutoCloseable {
    private final Scanner scanner;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
    }

    public String askString(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            if (!scanner.hasNextLine()) return null;

            String userInput = scanner.nextLine();
            if (userInput.isBlank()) {
                System.out.println(requiredValue + " cannot be empty.");
            } else {
                return userInput;
            }
        }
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
            System.out.print("Insert an integer from 1 to " + max + ": ");
        }
    }

    public Integer askInt(String requiredValue) {
        while (true) {
            System.out.print(requiredValue + ": ");
            if (!scanner.hasNextLine()) return null;

            try {
                int userInput = Integer.parseInt(scanner.nextLine());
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

            if (scanner.hasNextLine()) {
                try {
                    float userInput = Float.parseFloat(scanner.nextLine());
                    if (userInput > 0 && Float.isFinite(userInput)) {
                        return userInput;
                    }
                } catch (NumberFormatException e) {}
                System.out.println(requiredValue + " must be a positive decimal number, e.g 5.39.");
            } else {
                scanner.nextLine();
            }
        }
    }

    @Override
    public void close() throws Exception {
        scanner.close();
    }
}
