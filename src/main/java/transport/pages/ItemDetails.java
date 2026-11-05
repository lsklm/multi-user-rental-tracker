package transport.pages;

import domain.Item;
import domain.ItemStatus;
import domain.User;
import exceptions.BusinessException;
import exceptions.IllegalActionException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import service.ItemService;
import service.UserService;
import transport.ConsoleInput;

import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static transport.ConsoleUI.*;

public class ItemDetails extends Page {
    private final ItemService itemService;
    private final int itemId;
    private Item item;
    private final User owner;

    public ItemDetails(String name, String header, int itemId, ItemService itemService, UserService userService, ConsoleInput input, Scanner scanner) throws IllegalActionException, UserNotFoundException, RepositoryException {
        super(name, header, input, scanner);
        this.itemService = itemService;
        this.itemId = itemId;
        this.item = itemService.getItemById(itemId);
        this.owner = userService.getUserById(item.ownerId());
        setHeader(item.itemName());
    }

    @Override
    public void show() throws BusinessException, RepositoryException {
        while (true) {
            System.out.println(getHeader());
            List<String> itemDetails = List.of(
                    "description    " + item.description(),
                    "cost per day   " + item.costPerDay(),
                    "status         " + item.status().name().toLowerCase(Locale.ROOT),
                    "owner          " + owner.username(),
                    "listed         " + item.createdAt()
            );
            itemDetails.forEach(System.out::println);
            showMenu();
            Integer userChoice = input.askInt(2);
            if (userChoice == null) return;

            if (userChoice == 1) {
                if (item.status().equals(ItemStatus.UNLISTED))  {
                    try {
                        itemService.relistItem(item.itemId());
                        System.out.println(GREEN + item.itemName() + " relisted" + RESET);
                    } catch (IllegalActionException | RepositoryException e) {
                        System.out.println(RED + e.getMessage() + RESET);
                    }
                } else {
                    try {
                        itemService.delistItem(item.itemId());
                        System.out.println(GREEN + item.itemName() + " delisted" + RESET);
                    } catch (IllegalActionException e) {
                        System.out.println(RED + e.getMessage() + RESET);
                    }
                }
                item = itemService.getItemById(itemId);
            } else {
                return;
            }
        }
    }

    public void showMenu() {
        String option = item.status().equals(ItemStatus.UNLISTED) ? "Relist" : "Delist";
        System.out.println(ORANGE + "1) " + option + RESET);
        System.out.println(RED + "2) Back to list" + RESET);
    }
}
