package transport.pages;

import domain.Item;
import domain.ItemStatus;
import domain.User;
import transport.ConsoleInput;

import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static transport.ConsoleUI.*;

public class ItemDetails extends Page {
    private final Item item;
    private final User owner;

    public ItemDetails(String name, String header, int itemId, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        // Temporary hardcoded item
        this.item = new Item(itemId, 1, "Ladder", "6-step aluminium ladder", 5, "2026-10-28 13:10:00", ItemStatus.AVAILABLE);
        // this.item = ItemService.getItem(itemId);
        // Temporary hardcoded user
        this.owner = new User(1, "liisa");
        // this.user = UserService.getUser(item.ownerId());
        setHeader(item.itemName());
    }

    @Override
    public void show() {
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
                if (item.status().equals(ItemStatus.UNLISTED)) {
                    // itemService.relist(item.itemId());
                    System.out.println("Relisted");
                } else {
                    // itemService.delist(item.itemId());
                    System.out.println("Delisted");
                }
            } else {
                return;
            }
        }
    }

    public void showMenu() {
        if ("unlisted".equals(item.status().name().toLowerCase(Locale.ROOT))) {
            System.out.println(ORANGE + "1) Relist" + RESET);
        } else {
            System.out.println(ORANGE + "1) Delist" + RESET);
        }
        System.out.println(RED + "2) Back to list" + RESET);
    }
}
