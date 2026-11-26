package transport.pages;

import domain.LogLine;
import domain.Severity;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.InvalidInputException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import service.UserService;
import transport.ConsoleInput;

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
        System.out.println("Welcome to Rental tracker login!\n");
        while (true) {
            String username = input.askString("Name");
            if (username == null) return;

            try {
                userService.createOwner(username);
                return;
            } catch (InvalidInputException e) {
                System.out.println(RED + e.getMessage() + RESET);
                Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "entity=User error=" + e.getError()));
            } catch (BusinessException e) {
                System.out.println(RED + e.getMessage() + RESET);
                Logger.writeLog(new LogLine(Severity.WARN, "user.create_rejected", "error=" + e.getError()));
                return;
            } catch (RepositoryException e) {
                Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=owner.create error=" + e.getError()));
                throw e;
            }
        }
    }

}
