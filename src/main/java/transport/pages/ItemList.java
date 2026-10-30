package transport.pages;

import domain.Item;
import domain.ItemStatus;
import transport.ConsoleInput;
import transport.ConsoleUI;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class ItemList extends Page {
    private final ConsoleUI ui;
    private List<Item> items;
    private int batch;
    private int menuCount;
    private int start;
    private int end;
    private boolean hasNext;
    private boolean hasPrevious;

    public ItemList(String name, String header, ConsoleUI ui, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.ui = ui;
        this.batch = 1;
    }

    @Override
    public void show() {
        while (true) {
            System.out.println(getHeader());
            loadItems(0);
            showMenu();
            Integer userChoice = input.askInt(menuCount);
            if (userChoice == null) return;
            if (!handleChoiceAndContinue(userChoice)) {
                return;
            }
        }
    }

    private void loadItems(int offset) {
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
        // int itemsCount = itemService.getItemsCount();
        int itemsCount = 14;
        start = (batch - 1) * ui.MAX_ITEMS_PER_PAGE;
        end = Math.min(itemsCount, start + ui.MAX_ITEMS_PER_PAGE);
        hasNext = end < itemsCount;
        hasPrevious = start > 0;
    }

    public void showMenu() {
        List<String> menu = new ArrayList<>();
        int currentIndex = 0;

        for (int i = start; i < end; i++) {
            menu.add((i - start + 1) + ") " + items.get(i).itemName());
            currentIndex++;
        }

        if (hasNext) {
            menu.add(++currentIndex + ") Next page");
        }
        if (hasPrevious) {
            menu.add(++currentIndex + ") Previous page");
        }
        menu.add(++currentIndex + ") Back to menu");
        menu.forEach(System.out::println);

        menuCount = currentIndex;
    }

    private boolean handleChoiceAndContinue(int userChoice) {
        int itemsInMenu = menuCount - (hasNext ? 1 : 0) - (hasPrevious ? 1 : 0) - 1;
        int nextChoice = itemsInMenu + 1;
        int previousChoice = nextChoice + (hasNext ? 1 : 0);
        if (userChoice > 0 && userChoice <= itemsInMenu) {
            switch (this.getName()) {
                case "inventory" -> ui.showItemDetails(items.get(start + userChoice - 1).itemId());
                // case "rental-return" -> ui.showRentalDetails(rentals.get(userChoice - 1).rentalId());
            }
        } else if (userChoice == nextChoice && hasNext) {
            batch++;
        } else if (userChoice == previousChoice && hasPrevious) {
            batch--;
        } else {
            return false;
        }
        return true;
    }
}
