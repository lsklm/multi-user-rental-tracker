package transport.pages;

import domain.Item;
import domain.ItemStatus;
import domain.User;

import java.util.List;
import java.util.Locale;

public class ItemDetails extends Page {
    private final Item item;
    private final User owner;

    public ItemDetails(String name, String header, int itemId) {
        super(name, header);
        // Temporary hardcoded item
        this.item = new Item(1, 1, "Ladder", "6-step aluminium ladder", 5, "2026-10-28 13:10:00", ItemStatus.AVAILABLE);
        // this.item = ItemService.getItem(itemId);
        // Temporary hardcoded user
        this.owner = new User(1, "liisa", "", "2026-10-28 13:10:00");
        // this.user = UserService.getUser(item.ownerId());
        setHeader(item.itemName());
    }

    @Override
    public void show() {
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
