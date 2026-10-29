package transport;

import transport.pages.*;

import java.util.Scanner;

public class ConsoleUI {
    Scanner scanner;

    public ConsoleUI() {
        this.scanner = new Scanner(System.in);
    }

    public void run() {
        Page mainMenu = new MainMenu("main-menu", "Rental tracker");
        mainMenu.show();

        Page listAnItem = new ListAnItem("list-an-item", "List an item");
        listAnItem.show();

        Page inventory = new ItemList("inventory", "My inventory");
        inventory.show();

        Page itemDetails = new ItemDetails("item-details", "Item details", 1);
        itemDetails.show();

        Page rentalDetails = new RentalDetails("rental-details", "Rental details", 2);
        rentalDetails.show();

        scanner.close();
    }
}
