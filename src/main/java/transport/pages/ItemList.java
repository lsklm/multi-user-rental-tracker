package transport.pages;

import domain.*;
import exceptions.BusinessException;
import exceptions.IllegalActionException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleInput;
import transport.ConsoleUI;

import java.util.*;
import java.util.stream.Collectors;

import static transport.ConsoleUI.*;

public class ItemList extends Page {
    private final ConsoleUI ui;
    private final ItemService itemService;
    private final UserService userService;
    private final RentalService rentalService;
    private List<Item> items;
    private List<Rental> rentals;
    private int batch;
    private int menuCount;
    private int start;
    private int end;
    private boolean hasNext;
    private boolean hasPrevious;

    public ItemList(String name, String header, ConsoleUI ui, ItemService itemService, UserService userService, RentalService rentalService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.ui = ui;
        this.itemService = itemService;
        this.userService = userService;
        this.rentalService = rentalService;
        this.batch = 1;
    }

    @Override
    public void show() throws BusinessException, UserNotFoundException, RepositoryException {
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

    private void loadItems() throws IllegalActionException, RepositoryException {
        if (this.getName().equals("record-rental")) {
            items = rentalService.getAvailableItems();
        } else if (this.getName().equals("confirm-return")) {
            rentals = rentalService.getActiveRentals();
            var endDateByItemId = rentals.stream()
                .collect(Collectors.toMap(Rental::itemId, Rental::endTime));
            items = itemService.getRentedItems().stream()
                    .sorted(Comparator.comparing((Item item) -> endDateByItemId.get(item.itemId()), Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
        } else {
            items = itemService.getInventory();
        }
        int itemsCount = items.size();
        int batchCount = Math.max(1, (itemsCount + MAX_ITEMS_PER_PAGE - 1) / MAX_ITEMS_PER_PAGE);
        batch = Math.min(batch, batchCount);
        start = (batch - 1) * MAX_ITEMS_PER_PAGE;
        end = Math.min(itemsCount, start + MAX_ITEMS_PER_PAGE);
        hasNext = end < itemsCount;
        hasPrevious = start > 0;
    }

    public void showMenu() throws BusinessException, UserNotFoundException, RepositoryException {
        List<String> menu = new ArrayList<>();
        int currentIndex = 0;

        int maxLength = items.stream().mapToInt(item -> item.itemName().length()).max().orElse(0);
        for (int i = start; i < end; i++) {
            Item item = items.get(i);
            String secondColumn = switch (this.getName()) {
                case "inventory" -> item.status().name().toLowerCase(Locale.ROOT);
                case "record-rental" -> String.valueOf(item.costPerDay());
                case "confirm-return" -> getRenterName(item.itemId()).username();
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

    private boolean handleChoiceAndContinue(int userChoice) throws BusinessException, UserNotFoundException, RepositoryException {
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

    private User getRenterName(int itemId) throws BusinessException, UserNotFoundException, RepositoryException {
        int renterId = rentals.stream()
                .filter(rental -> rental.itemId() == itemId && rental.status() == RentalStatus.ACTIVE)
                .mapToInt(Rental::renterId)
                .findFirst()
                .orElseThrow(() -> new BusinessException("No matching rental found for item ID: " + itemId + "."));
        return userService.getUserById(renterId);
    }
}
