package transport.pages;

import transport.ConsoleInput;
import transport.ConsoleUI;

import java.util.List;
import java.util.Scanner;

import static transport.ConsoleUI.RED;
import static transport.ConsoleUI.RESET;

public class MainMenu extends Page {
    private final ConsoleUI ui;

    public MainMenu(String name, String header, ConsoleUI ui, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.ui = ui;
        setMenu(List.of(
                "List an item",
                "View my inventory",
                "Record a rental",
                "Confirm a return",
                "Exit"
        ));
    }

    @Override
    public void show() {
        while (true) {
            System.out.println(getHeader());
            showMenu();
            Integer userInput = input.askInt(5);
            if (userInput == null) return;
            switch (userInput) {
                case 1 -> ui.showListAnItem();
                case 2 -> ui.showInventory();
                case 3 -> ui.showRecordRental();
                case 4 -> ui.showConfirmReturn();
                default -> {
                    return;
                }
            }
        }
    }

    private void showMenu() {
        List<String> menu = getMenu();
        for (int i = 0; i < menu.size(); i ++) {
            String menuText = (i + 1) + ") " + menu.get(i);
            if (i == menu.size() - 1) {
                menuText = RED + menuText + RESET;
            }
            System.out.println(menuText);
        }
    }
}
