package transport.pages;

import domain.LogLine;
import domain.Severity;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import transport.ConsoleInput;
import transport.ConsoleUI;

import java.util.List;
import java.util.Scanner;

import static transport.ConsoleUI.*;

public class MainMenu extends Page {
    private final ConsoleUI ui;

    public MainMenu(String name, String header, ConsoleUI ui, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.ui = ui;
    }

    @Override
    public void show() throws BusinessException, RepositoryException, InfrastructureException {
        while (true) {
            System.out.println(getHeader());
            showMenu();
            Integer userInput = input.askInt(5);
            if (userInput == null) return;
            try {
                switch (userInput) {
                    case 1 -> ui.showListAnItem();
                    case 2 -> ui.showInventory();
                    case 3 -> ui.showRecordRental();
                    case 4 -> ui.showConfirmReturn();
                    default -> {
                        return;
                    }
                }
            } catch (BusinessException e) {
                System.out.println(RED + e.getMessage() + RESET);
                if ("no_such_list".equals(e.getError())) {
                    Logger.writeLog(new LogLine(Severity.ERROR, "ui.display_list", "error=" + e.getError()));
                }
            } catch (RepositoryException e) {
                System.out.println(RED + e.getMessage() + RESET);
            }
        }
    }

    private void showMenu() {
        List<String> menu = List.of(
                "List an item",
                "View my inventory",
                "Browse listings",
                "Confirm a return",
                "Exit"
        );
        for (int i = 0; i < menu.size(); i ++) {
            String menuText = (i + 1) + ") " + menu.get(i);
            if (i == menu.size() - 1) {
                menuText = BOLD + RED + menuText + RESET;
            }
            System.out.println(menuText);
        }
    }
}
