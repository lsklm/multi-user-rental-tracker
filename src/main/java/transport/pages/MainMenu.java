package transport.pages;

import transport.ConsoleInput;

import java.util.List;
import java.util.Scanner;

public class MainMenu extends Page {
    public MainMenu(String name, String header, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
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
        System.out.println(getHeader());
        showMenu();
    }

    private void showMenu() {
        List<String> menu = getMenu();
        for (int i = 0; i < menu.size(); i ++) {
            System.out.println((i + 1) + ") " + menu.get(i));
        }
    }
}
