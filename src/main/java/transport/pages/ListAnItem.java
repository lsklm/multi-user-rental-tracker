package transport.pages;

import domain.LogLine;
import domain.Severity;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.InvalidInputException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import service.ItemService;
import transport.ConsoleInput;

import java.util.Scanner;

import static transport.ConsoleUI.GREEN;
import static transport.ConsoleUI.RESET;

public class ListAnItem extends Page {
    ItemService itemService;
    ConsoleInput input;

    public ListAnItem(String name, String header, ItemService itemService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.itemService = itemService;
        this.input = input;
    }

    @Override
    public void show() throws BusinessException, RepositoryException, InfrastructureException {
        System.out.println(getHeader());
        String itemName = input.askString("Name");
        if (itemName == null) return;
        String description = input.askString("Description");
        if (description == null) return;
        Float costPerDay = input.askFloat("Cost per day");
        if (costPerDay == null) return;

        try {
            itemService.createItem(itemName, description, costPerDay);
            System.out.println(GREEN + itemName + " added to inventory." + RESET);
        } catch (InvalidInputException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "entity=Item error=" + e.getError()));
            throw e;
        } catch (BusinessException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "item.listing_rejected", "error=" + e.getError()));
            throw e;
        } catch (RepositoryException e) {
            Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=item.listing error=" + e.getError()));
            throw e;
        }
    }
}
