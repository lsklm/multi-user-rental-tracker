package transport;

import transport.pages.*;

import java.util.Scanner;

public class ConsoleUI {
    public final int MAX_ITEMS_PER_PAGE = 5;
    Scanner scanner;
    ConsoleInput input;

    public ConsoleUI() {
        this.scanner = new Scanner(System.in);
        this.input = new ConsoleInput(scanner);

    }

    public void run() {
        showMainMenu();
    }

    public void showMainMenu() {
        Page page = new MainMenu("main-menu", "Rental tracker", this, input, scanner);
        page.show();
    }

    public void showListAnItem() {
        Page page = new ListAnItem("list-an-item", "List an item", input, scanner);
        page.show();
    }

    public void showInventory() {
        Page page = new ItemList("inventory", "My inventory", this, input, scanner);
        page.show();
    }

    public void showItemDetails(int itemId) {
        Page page = new ItemDetails("item-details", "Item details", itemId, input, scanner);
        page.show();
    }

    public void showRecordRental() {
        Page page = new ItemList("record-rental", "Record rental", this, input, scanner);
        page.show();
    }

    public void showRentalReturn() {
        Page page = new ItemList("rental-return", "Rental return", this, input, scanner);
        page.show();
    }

    public void showRentalDetails(int rentalId) {
        Page page = new RentalDetails("rental-details", "Rental details", rentalId, input, scanner);
        page.show();
    }
}
