package transport.pages;

import domain.ItemValidator;
import domain.LogLine;
import domain.Severity;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.InvalidInputException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import service.ItemService;
import transport.ConsoleInput;
import transport.ValidatedInput;

import java.util.Scanner;

import static transport.ConsoleUI.*;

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

        String itemName = ValidatedInput.ask(
                () -> input.askString("Name"),
                ItemValidator::validateName,
                "Item"
        );
        if (itemName == null) return;

        String description = ValidatedInput.ask(
                () -> input.askString("Description"),
                ItemValidator::validateDescription,
                "Item"
        );
        if (description == null) return;

        Float costPerDay = ValidatedInput.ask(
                () -> input.askFloat("Cost per day", "cost"),
                ItemValidator::validateCost,
                "Item"
        );
        if (costPerDay == null) return;

        try {
            itemService.createItem(itemName, description, costPerDay);
            System.out.println(GREEN + itemName + " added to inventory." + RESET);
        } catch (InvalidInputException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "entity=Item field=" + e.getField() + " error=" + e.getError()));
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
