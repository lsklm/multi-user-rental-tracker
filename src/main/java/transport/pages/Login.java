package transport.pages;

import exceptions.BusinessException;
import exceptions.RepositoryException;
import service.UserService;
import transport.ConsoleInput;

import java.util.Scanner;

public class Login extends Page {
    UserService userService;

    public Login(String name, String header, UserService userService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.userService = userService;
    }

    public void show() throws BusinessException, RepositoryException {
        while (true) {
            System.out.println("1) Log in\n2) Register");
            Integer choice = input.askInt(2);
            if (choice == null) return;
            String username = input.askString("Username");
            if (username == null) return;
            String password;
            try {
                password = input.askPassword();
            } catch (IllegalStateException exception) {
                throw new BusinessException(exception.getMessage());
            }
            if (password == null) return;
            try {
                if (choice == 2) {
                    userService.register(username, password);
                }
                userService.login(username, password);
                return;
            } catch (IllegalArgumentException | BusinessException exception) {
                System.out.println(exception.getMessage());
            }
        }
    }

}
