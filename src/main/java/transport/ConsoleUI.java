package transport;

import domain.LogLine;
import domain.Severity;
import domain.User;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import infrastructure.Logger;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.pages.*;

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
    ItemService itemService;
    UserService userService;
    RentalService rentalService;
    User owner;

    public ConsoleUI(ItemService itemService, UserService userService, RentalService rentalService) {
        this.scanner = new Scanner(System.in);
        this.input = new ConsoleInput(scanner);
        this.itemService = itemService;
        this.userService = userService;
        this.rentalService = rentalService;
    }

    public void run() throws BusinessException, RepositoryException, InfrastructureException {
        Optional<User> existingOwner = findOwner();
        if (existingOwner.isEmpty()) {
            showLogin();
            existingOwner = findOwner();
        }
        owner = existingOwner.orElseThrow(() -> new BusinessException("Cannot log in."));
        showMainMenu();
    }

    public void showLogin() throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new Login("login", "Welcome to Rental Tracker", userService, input, scanner);
        page.show();
    }

    public void showMainMenu() throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new MainMenu("main-menu", "Rental tracker", this, input, scanner);
        page.show();
    }

    public void showListAnItem() throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new ListAnItem("list-an-item", "List an item", itemService, input, scanner);
        page.show();
    }

    public void showInventory() throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new ItemList("inventory", "My inventory", this, itemService, userService, rentalService, input, scanner);
        page.show();
    }

    public void showItemDetails(int itemId) throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new ItemDetails("item-details", "Item details", itemId, itemService, userService, input, scanner);
        page.show();
    }

    public void showRecordRental() throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new ItemList("record-rental", "Record a rental", this, itemService, userService, rentalService, input, scanner);
        page.show();
    }

    public void showAddNewRental(int itemId) throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new AddNewRental("add-new-rental", "Add new rental", itemId, itemService, userService, rentalService, input,scanner);
        page.show();
    }

    public void showConfirmReturn() throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new ItemList("confirm-return", "Confirm a return", this, itemService, userService, rentalService, input, scanner);
        page.show();
    }

    public void showRentalDetails(int rentalId) throws BusinessException, RepositoryException, InfrastructureException {
        Page page = new RentalDetails("rental-details", "Rental details", rentalId, itemService, userService, rentalService, input, scanner);
        page.show();
    }

    private Optional<User> findOwner() throws RepositoryException, InfrastructureException {
        try {
            return userService.getOwner();
        } catch (RepositoryException e) {
            try {
                Logger.writeLog(new LogLine(
                        Severity.ERROR,
                        "db.query",
                        Logger.field("op", "session.owner_lookup") + " "
                                + Logger.field("error", e.getError()) + " "
                                + Logger.exceptionContext(e)
                ));
            } catch (InfrastructureException logError) {
                logError.addSuppressed(e);
                throw logError;
            }
            throw e;
        }
    }
}
