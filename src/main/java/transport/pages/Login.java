package transport.pages;

import exceptions.BusinessException;
import service.UserService;
import transport.ConsoleInput;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Scanner;

public class Login extends Page {
    UserService userService;

    public Login(String name, String header, UserService userService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.userService = userService;
    }

    public void show() throws BusinessException {
        System.out.println("Welcome to Rental tracker login!\n");
        String username = input.askString("Name");
        if (username == null) return;
        userService.createOwner(username);
    }

}
