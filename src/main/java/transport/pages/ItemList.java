package transport.pages;

import domain.Item;
import domain.ItemStatus;
import transport.ConsoleInput;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class ItemList extends Page {
    private List<Item> items;
    private int batch;
    private int batchCount;
    private int menuMax;

    public ItemList(String name, String header, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.items = List.of(
                // Temporary hardcoded list
                new Item(1,  1, "Ladder",          "6-step aluminium ladder",   5, "2026-10-28 13:10:00", ItemStatus.AVAILABLE),
                new Item(2,  1, "Drill",           "Cordless hammer drill",     4, "2026-10-28 13:10:00", ItemStatus.RENTED),
                new Item(3,  1, "Tent",            "4-person dome tent",        8, "2026-10-28 13:10:00", ItemStatus.UNLISTED),
                new Item(4,  1, "Pressure washer", "Electric, 110 bar",         7, "2026-10-28 13:10:00", ItemStatus.AVAILABLE),
                new Item(5,  1, "Sander",          "Random orbital sander",     3, "2026-10-28 13:10:00", ItemStatus.AVAILABLE),
                new Item(6,  1, "Chainsaw",        "Petrol, 40cm bar",          9, "2026-10-28 13:10:00", ItemStatus.RENTED),
                new Item(7,  1, "Gazebo",          "3x3m pop-up gazebo",        6, "2026-10-28 13:10:00", ItemStatus.AVAILABLE),
                new Item(8,  1, "Wheelbarrow",     "90L builder's barrow",      2, "2026-10-28 13:10:00", ItemStatus.AVAILABLE),
                new Item(9,  1, "Hedge trimmer",   "Electric, 60cm blade",      4, "2026-10-28 13:10:00", ItemStatus.AVAILABLE),
                new Item(10, 1, "Tile cutter",     "Manual, 600mm",             5, "2026-10-28 13:10:00", ItemStatus.RENTED),
                new Item(11, 1, "Cement mixer",    "120L drum",                12, "2026-10-28 13:10:00", ItemStatus.RENTED),
                new Item(12, 1, "Scaffold tower",  "4m working height",        15, "2026-10-28 13:10:00", ItemStatus.RENTED),
                new Item(13, 1, "Generator",       "Petrol, 2.2kW",            10, "2026-10-28 13:10:00", ItemStatus.RENTED),
                new Item(14, 1, "Jigsaw",          "Corded, variable speed",    3, "2026-10-28 13:10:00", ItemStatus.UNLISTED)
        );
        this.batch = 1;
        this.batchCount = (items.size() + 4) / 5;
    }

    public int getMenuMax() {
        return menuMax;
    }

    @Override
    public void show() {
        System.out.println(getHeader());
        showMenu();
    }

    public void showMenu() {
        List<String> menu = new ArrayList<>();
        int start = (batch - 1) * 5;
        int end = Math.min(items.size() - start, 5);

        for (int i = start; i < end; i++) {
            menu.add((i - start + 1) + ") " + items.get(i).itemName());
        }

        int currentIndex = end;
        if (batch < batchCount) {
            menu.add(++currentIndex + ") Next page");
        }
        if (batch > 1) {
            menu.add(++currentIndex + ") Previous page");
        }
        menu.add(++currentIndex + ") Back to menu");
        menu.forEach(System.out::println);

        menuMax = menu.size();
    }
}
