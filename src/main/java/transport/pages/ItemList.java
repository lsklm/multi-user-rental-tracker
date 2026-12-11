package transport.pages;

import domain.*;
import exceptions.*;
import infrastructure.Logger;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleInput;
import transport.ConsoleUI;

import java.util.*;

import static transport.ConsoleUI.*;

public class ItemList extends Page {
    private final ConsoleUI ui;
    private final ItemService itemService;
    private final UserService userService;
    private final RentalService rentalService;
    private List<Item> items;
    private List<ReturnRow> returnRows;
    private List<ListingRow> listingRows;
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
    public void show() throws BusinessException, RepositoryException, InfrastructureException {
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

    private void loadItems() throws BusinessException, RepositoryException, InfrastructureException {
        try {
            if (this.getName().equals("record-rental")) {
                List<ListingRow> rows = new ArrayList<>();
                for (Item item : rentalService.getAvailableItems()) {
                    User owner = userService.getUserById(item.ownerId());
                    rows.add(new ListingRow(item, owner));
                }
                listingRows = List.copyOf(rows);
                items = listingRows.stream()
                        .map(ListingRow::item)
                        .toList();
            } else if (this.getName().equals("confirm-return")) {
                List<ReturnRow> rows = new ArrayList<>();
                for (Rental rental : rentalService.getActiveRentals()) {
                    Item item = itemService.getOwnedItemById(rental.itemId());
                    User renter = userService.getUserById(rental.renterId());
                    rows.add(new ReturnRow(item, rental, renter));
                }
                rows.sort(Comparator.comparing(row -> row.rental().endTime()));
                returnRows = List.copyOf(rows);
                items = returnRows.stream()
                        .map(ReturnRow::item)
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
        } catch (BusinessException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "items.cannot_load", "list=" + this.getName() + " error=" + e.getError()));
            throw e;
        } catch (RepositoryException e) {
            Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=items.load list=" + this.getName() + " error=" + e.getError()));
            throw e;
        }
    }

    public void showMenu() throws BusinessException {
        List<String> menu = new ArrayList<>();
        int currentIndex = 0;

        int maxLength = items.stream().mapToInt(item -> item.itemName().length()).max().orElse(0);
        for (int i = start; i < end; i++) {
            Item item = items.get(i);
            String secondColumn = switch (this.getName()) {
                case "inventory" -> item.status().name().toLowerCase(Locale.ROOT);
                case "record-rental" -> item.costPerDay() + "  " + listingRows.get(i).owner().username();
                case "confirm-return" -> returnRows.get(i).renter().username();
                default -> throw new BusinessException("No such list: " + this.getName(), "no_such_list");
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

    private boolean handleChoiceAndContinue(int userChoice) throws BusinessException, RepositoryException, InfrastructureException {
        int itemsInMenu = menuCount - (hasNext ? 1 : 0) - (hasPrevious ? 1 : 0) - 1;
        int nextChoice = itemsInMenu + 1;
        int previousChoice = nextChoice + (hasNext ? 1 : 0);
        if (userChoice <= itemsInMenu) {
            int itemId = items.get(start + userChoice - 1).itemId();
            switch (this.getName()) {
                case "record-rental" -> ui.showAddNewRental(itemId);
                case "confirm-return" -> ui.showRentalDetails(returnRows.get(start + userChoice - 1).rental().rentalId());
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

    private record ReturnRow(Item item, Rental rental, User renter) {}
    private record ListingRow(Item item, User owner) {}
}
