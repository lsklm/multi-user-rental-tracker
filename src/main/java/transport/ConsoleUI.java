package transport;

import transport.pages.ItemList;
import transport.pages.ListAnItem;
import transport.pages.MainMenu;
import transport.pages.Page;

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

        scanner.close();
    }
}
