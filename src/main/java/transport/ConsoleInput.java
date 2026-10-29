package transport;

import java.util.Scanner;

public class ConsoleInput implements AutoCloseable {
    private final Scanner scanner;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
    }

    public String askString(String requiredValue) {
        System.out.print(requiredValue + ": ");
        while (scanner.hasNextLine()) {
            String userInput = scanner.nextLine();
            if (userInput.isBlank()) {
                System.out.println(requiredValue + " cannot be empty.");
            } else {
                return userInput;
            }
        }
        return null;
    }

    public Integer askInt(int max) {
        while (scanner.hasNext()) {
            if (scanner.hasNextInt()) {
                int userInput = scanner.nextInt();
                if (userInput > 0 && userInput <= max) {
                    return userInput;
                }
            } else {
                scanner.next();
            }
            System.out.println("Insert an integer from 1 to " + max + ".");
        }
        return null;
    }

    public Float askFloat(String requiredValue) {
        System.out.print(requiredValue + ": ");
        while (scanner.hasNext()) {
            if (scanner.hasNextFloat()) {
                float userInput = scanner.nextFloat();
                if (userInput > 0 && Float.isFinite(userInput)) {
                    return userInput;
                }
            } else {
                scanner.next();
            }
            System.out.println(requiredValue + " must be a positive decimal number, e.g 5.39.");
        }
        return null;
    }

    @Override
    public void close() throws Exception {
        scanner.close();
    }
}
