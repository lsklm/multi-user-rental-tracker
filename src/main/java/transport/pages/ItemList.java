package transport.pages;

import domain.*;
import exceptions.BusinessException;
import exceptions.IllegalActionException;
import exceptions.UserNotFoundException;
import service.RentalService;
import transport.ConsoleInput;
import transport.ConsoleUI;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static transport.ConsoleUI.*;

public class ItemList extends Page {
    private final ConsoleUI ui;
    private final RentalService rentalService;
    private List<Item> items;
    private List<Rental> rentals;
    private List<User> users;
    private int batch;
    private int menuCount;
    private int start;
    private int end;
    private boolean hasNext;
    private boolean hasPrevious;

    public ItemList(String name, String header, ConsoleUI ui, RentalService rentalService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.ui = ui;
        this.rentalService = rentalService;
        this.batch = 1;
    }

    @Override
    public void show() throws BusinessException, UserNotFoundException {
        while (true) {
            System.out.println(getHeader());
            loadItems();
            showMenu();
            Integer userChoice = input.askInt(menuCount);
            if (userChoice == null) return;
            if (!handleChoiceAndContinue(userChoice)) {
                return;
            }
        }
    }

    private void loadItems() throws IllegalActionException {
        List<Item> allItems = List.of(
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
        if (this.getName().equals("record-rental")) {
            items = rentalService.getAvailableItems();
        } else if (this.getName().equals("confirm-return")) {
            items = allItems.stream()
                    .filter(item -> item.status() == ItemStatus.RENTED)
                    .toList();
            rentals = rentalService.getActiveRentals();
        } else {
            items = allItems;
        }

        users = List.of(
                new User(1, "liisa"),
                new User(2, "meelis"),
                new User(3, "marili"),
                new User(4, "siim")
        );
        // int itemsCount = itemService.getItemsCount();
        int itemsCount = items.size();
        start = (batch - 1) * MAX_ITEMS_PER_PAGE;
        end = Math.min(itemsCount, start + MAX_ITEMS_PER_PAGE);
        hasNext = end < itemsCount;
        hasPrevious = start > 0;
    }

    public void showMenu() throws BusinessException {
        List<String> menu = new ArrayList<>();
        int currentIndex = 0;

        int maxLength = items.stream().mapToInt(item -> item.itemName().length()).max().orElse(0);
        for (int i = start; i < end; i++) {
            Item item = items.get(i);
            String secondColumn = switch (this.getName()) {
                case "inventory" -> item.status().name().toLowerCase(Locale.ROOT);
                case "record-rental" -> String.valueOf(item.costPerDay());
                case "confirm-return" -> getRenterName(item.itemId());
                default -> throw new BusinessException("No such list: " + this.getName());
            };
            String menuItem = (i - start + 1) + ") " + item.itemName() + " ".repeat(maxLength - item.itemName().length() + 1) + secondColumn;
            menu.add(menuItem);
            currentIndex++;
        }

        if (hasNext) {
            menu.add(ORANGE + ++currentIndex + ") Next page" + RESET);
        }
        if (hasPrevious) {
            menu.add(ORANGE + ++currentIndex + ") Previous page" + RESET);
        }
        menu.add(BOLD + RED + ++currentIndex + ") Back to menu" + RESET);
        menu.forEach(System.out::println);

        menuCount = currentIndex;
    }

    private boolean handleChoiceAndContinue(int userChoice) throws BusinessException, UserNotFoundException {
        int itemsInMenu = menuCount - (hasNext ? 1 : 0) - (hasPrevious ? 1 : 0) - 1;
        int nextChoice = itemsInMenu + 1;
        int previousChoice = nextChoice + (hasNext ? 1 : 0);
        if (userChoice <= itemsInMenu) {
            int itemId = items.get(start + userChoice - 1).itemId();
            switch (this.getName()) {
                case "record-rental" -> ui.showAddNewRental(itemId);
                case "confirm-return" -> ui.showRentalDetails(getItemRentalId(itemId));
                default -> ui.showItemDetails(itemId);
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

    private int getItemRentalId(int itemId) throws BusinessException {
        return rentals.stream()
                .filter(rental -> rental.itemId() == itemId && rental.status() == RentalStatus.ACTIVE)
                .mapToInt(Rental::rentalId)
                .findFirst()
                .orElseThrow(() -> new BusinessException("No matching rental found for item ID: " + itemId + "."));
    }

    private String getRenterName(int itemId) throws BusinessException {
        int renterId = rentals.stream()
                .filter(rental -> rental.itemId() == itemId && rental.status() == RentalStatus.ACTIVE)
                .mapToInt(Rental::renterId)
                .findFirst()
                .orElseThrow(() -> new BusinessException("No matching rental found for item ID: " + itemId + "."));
        return users.stream()
                .filter(user -> user.id() == renterId)
                .map(User::username)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Unable to find renter name."));
    }
}
