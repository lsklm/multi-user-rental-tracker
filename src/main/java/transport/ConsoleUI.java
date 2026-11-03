package transport;

import domain.User;
import exceptions.BusinessException;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;
import service.RentalService;
import service.UserService;
import transport.pages.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.Scanner;

public class ConsoleUI {
    public static final int MAX_ITEMS_PER_PAGE = 5;
    public static final String RESET = "\u001B[0m";
    public static final String BOLD = "\u001b[1m";
    public static final String GREEN = "\u001B[32m";
    public static final String ORANGE = "\u001B[38;2;255;165;0m";
    public static final String RED = "\u001B[31m";

    Scanner scanner;
    ConsoleInput input;
    UserRepository userRepository;
    UserService userService;
    ItemRepository itemRepository;
    RentalRepository rentalRepository;
    RentalService rentalService;
    User owner;

    public ConsoleUI(Connection connection) {
        this.scanner = new Scanner(System.in);;
        this.input = new ConsoleInput(scanner);;
        this.userRepository = new UserRepository(connection);
        this.userService = new UserService(userRepository);
        this.itemRepository = new ItemRepository(connection);
        this.rentalRepository = new RentalRepository(connection);
        this.rentalService = new RentalService(itemRepository, rentalRepository, userService);
    }

    public void run() throws BusinessException {
            if (userService.getOwner().isEmpty()) {
                showLogin();
            }
            owner = userService.getOwner().orElseThrow(() -> new BusinessException("Cannot log in."));
            showMainMenu();
    }

    public void showLogin() throws BusinessException {
        Page page = new Login("login", "Welcome to Rental Tracker", userService, input, scanner);
        page.show();
    }

    public void showMainMenu() throws BusinessException {
        Page page = new MainMenu("main-menu", "Rental tracker", this, input, scanner);
        page.show();
    }

    public void showListAnItem() throws BusinessException {
        Page page = new ListAnItem("list-an-item", "List an item", input, scanner);
        page.show();
    }

    public void showInventory() throws BusinessException {
        Page page = new ItemList("inventory", "My inventory", this, rentalService, input, scanner);
        page.show();
    }

    public void showItemDetails(int itemId) throws BusinessException {
        Page page = new ItemDetails("item-details", "Item details", itemId, input, scanner);
        page.show();
    }

    public void showRecordRental() throws BusinessException {
        Page page = new ItemList("record-rental", "Record a rental", this, rentalService, input, scanner);
        page.show();
    }

    public void showAddNewRental(int itemId) throws BusinessException {
        Page page = new AddNewRental("add-new-rental", "Add new rental", itemId, rentalService, input,scanner);
        page.show();
    }

    public void showConfirmReturn() throws BusinessException {
        Page page = new ItemList("confirm-return", "Confirm a return", this, rentalService, input, scanner);
        page.show();
    }

    public void showRentalDetails(int rentalId) throws BusinessException {
        Page page = new RentalDetails("rental-details", "Rental details", rentalId, rentalService, input, scanner);
        page.show();
    }
}
