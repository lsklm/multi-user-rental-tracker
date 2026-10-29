package transport;

import transport.pages.*;

import java.util.Scanner;

public class ConsoleUI {
    Scanner scanner;
    ConsoleInput input;

    public ConsoleUI() {
        this.scanner = new Scanner(System.in);
        this.input = new ConsoleInput(scanner);
    }

    public void run() {

        Page mainMenu = new MainMenu("main-menu", "Rental tracker", input, scanner);
        mainMenu.show();
        int userChoice = input.askInt(5);

        Page listAnItem = new ListAnItem("list-an-item", "List an item", input, scanner);
        listAnItem.show();

        Page inventory = new ItemList("inventory", "My inventory", input, scanner);
        inventory.show();
        userChoice = input.askInt(((ItemList) inventory).getMenuMax());

        Page itemDetails = new ItemDetails("item-details", "Item details", 1, input, scanner);
        itemDetails.show();
        userChoice = input.askInt(2);

        Page rentalDetails = new RentalDetails("rental-details", "Rental details", 2, input, scanner);
        rentalDetails.show();
        userChoice = input.askInt(2);
    }
}
