package transport;

import domain.LogLine;
import domain.Severity;
import exceptions.InfrastructureException;
import exceptions.InvalidInputException;
import infrastructure.Logger;

import static transport.ConsoleUI.RED;
import static transport.ConsoleUI.RESET;

public class ValidatedInput {

    private ValidatedInput() {}

    @FunctionalInterface
    public interface Validator<T> {
        void validate(T value) throws InvalidInputException;
    }

    @FunctionalInterface
    public interface Reader<T> {
        T get() throws InfrastructureException;
    }

    public static <T> T ask(
            Reader<T> reader,
            Validator<T> validator,
            String entity
    ) throws InfrastructureException {
        while (true) {
            T value = reader.get();
            if (value == null) return null;

            try {
                validator.validate(value);
                return value;
            } catch (InvalidInputException e) {
                Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "entity=" + entity + " field=" + e.getField() + " error=" + e.getError()));
                System.out.println(RED + e.getMessage() + RESET);
            }
        }
    }
}
