package transport.pages;

import domain.Item;
import domain.ItemStatus;

import java.util.List;
import java.util.Locale;

public class ItemDetails extends Page {
    private final Item item;

    public ItemDetails(String name, String header, int itemId) {
        super(name, header);
        // this.item = ItemService.getItem(itemId);
        // Temporary hardcoded item
        this.item = new Item(1, 1, "Ladder", "6-step aluminium ladder", 5, "2026-10-28 13:10:00", ItemStatus.AVAILABLE);
        setHeader(item.itemName());
    }

    @Override
    public void show() {
        System.out.println(getHeader());
        List<String> itemDetails = List.of(
                "description    " + item.description(),
                "cost per day   " + item.costPerDay(),
                "status         " + item.status().name().toLowerCase(Locale.ROOT),
                // "owner          " + UserService.getUser(item.ownerId()).username(),
                "owner          " + "liisa", // Replace later with username from database
                "listed         " + item.createdAt()
                );
        itemDetails.forEach(System.out::println);
        showMenu();
    }

    public void showMenu() {
        if ("unlisted".equals(item.status().name().toLowerCase(Locale.ROOT))) {
            System.out.println("1) Relist");
        } else {
            System.out.println("1) Delist");
        }
        System.out.println("2) Back to list");
    }
}
