package transport;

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
        scanner.close();
    }
}
