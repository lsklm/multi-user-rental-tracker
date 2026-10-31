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
                // item.status().equals(ItemStatus.UNLISTED) ? itemService.relist(item.itemId()) : itemService.delist(item.itemId());

                String option = item.status().equals(ItemStatus.UNLISTED) ? "Relisted" : "Delisted";
                System.out.println(option);
            } else {
                return;
            }
        }
    }

    public void showMenu() {
        String option = item.status().name().toLowerCase(Locale.ROOT).equals("unlisted") ? "Relist" : "Delist";
        System.out.println(ORANGE + "1) " + option + RESET);
        System.out.println(RED + "2) Back to list" + RESET);
    }
}
