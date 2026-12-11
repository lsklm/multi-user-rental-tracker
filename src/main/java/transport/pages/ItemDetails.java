package transport.pages;

import domain.*;
import exceptions.*;
import infrastructure.Logger;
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

    public ItemDetails(String name, String header, int itemId, ItemService itemService, UserService userService, ConsoleInput input, Scanner scanner) throws BusinessException, RepositoryException, InfrastructureException {
        super(name, header, input, scanner);
        this.itemService = itemService;
        try {
            this.itemId = itemId;
            this.item = itemService.getOwnedItemById(itemId);
            this.owner = userService.getUserById(item.ownerId());
            setHeader(item.itemName());
        } catch (BusinessException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "item.load_details_rejected", "item_id=" + itemId + " error=" + e.getError()));
            throw e;
        } catch (RepositoryException e) {
            Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=item_details.load item_id=" + itemId + " error=" + e.getError()));
            throw e;
        }
    }

    @Override
    public void show() throws BusinessException, RepositoryException, InfrastructureException {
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
                    } catch (BusinessException e) {
                        System.out.println(RED + e.getMessage() + RESET);
                        Logger.writeLog(new LogLine(Severity.WARN, "item.relist_rejected", "item_id=" + item.itemId() + " error=" + e.getError()));
                    } catch (RepositoryException e) {
                        System.out.println(RED + e.getMessage() + RESET);
                        Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=item.relist item_id=" + itemId + " error=" + e.getError()));
                    }
                } else {
                    try {
                        itemService.delistItem(item.itemId());
                        System.out.println(GREEN + item.itemName() + " delisted" + RESET);
                    } catch (BusinessException e) {
                        System.out.println(RED + e.getMessage() + RESET);
                        Logger.writeLog(new LogLine(Severity.WARN, "item.delist_rejected", "item_id=" + item.itemId() + " error=" + e.getError()));
                    } catch (RepositoryException e) {
                        System.out.println(RED + e.getMessage() + RESET);
                        Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=item.delist item_id=" + itemId + " error=" + e.getError()));

                    }
                }
                try {
                    item = itemService.getOwnedItemById(itemId);
                } catch (BusinessException e) {
                    Logger.writeLog(new LogLine(Severity.WARN, "item.refresh_rejected", "item_id=" + itemId + " error=" + e.getError()));
                    throw e;
                } catch (RepositoryException e) {
                    Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=item_details.refresh item_id=" + itemId + " error=" + e.getError()));
                    throw e;
                }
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
