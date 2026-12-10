package transport.pages;

import domain.LogLine;
import domain.Severity;
import domain.UserValidator;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import service.UserService;
import transport.ConsoleInput;
import transport.ValidatedInput;

import java.util.Scanner;

import static transport.ConsoleUI.RED;
import static transport.ConsoleUI.RESET;

public class Login extends Page {
    UserService userService;

    public Login(String name, String header, UserService userService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.userService = userService;
    }

    public void show() throws BusinessException, RepositoryException, InfrastructureException {
        while (true) {
            System.out.println(getHeader());
            System.out.println("1) Log in\n2) Register");
            Integer choice = input.askInt(2);
            System.out.println("\n");
            if (choice == null) return;

            String username = ValidatedInput.ask(() ->
                    input.askString("Username"),
                    UserValidator::validateUsername,
                    "User");
            if (username == null) return;

            String password = ValidatedInput.ask(
                    input::askPassword,
                    UserValidator::validatePassword,
                    "User");
            if (password == null) return;

            try {
                if (choice == 2) {
                    userService.register(username, password);
                }
                userService.login(username, password);
                return;
            } catch (BusinessException exception) {
                System.out.println(RED + exception.getMessage() + RESET);
                Logger.writeLog(new LogLine(Severity.WARN, "auth.rejected", "op=session.authenticate error=" + exception.getError()));
            } catch (RepositoryException exception) {
                try {
                    Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=session.authenticate error=" + exception.getError()));
                } catch (InfrastructureException logError) {
                    logError.addSuppressed(exception);
                    throw logError;
                }
                throw exception;
            }
        }
    }

}
