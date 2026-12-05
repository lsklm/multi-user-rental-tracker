package transport.pages;

import domain.*;
import exceptions.*;
import infrastructure.Logger;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleInput;
import transport.ValidatedInput;

import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static transport.ConsoleUI.GREEN;
import static transport.ConsoleUI.RESET;

public class AddNewRental extends Page {
    private final RentalService rentalService;
    private final int itemId;
    private final Item item;
    private final User owner;


    public AddNewRental(String name, String header, int itemId, ItemService itemService, UserService userService, RentalService rentalService, ConsoleInput input, Scanner scanner) throws BusinessException, RepositoryException, UserNotFoundException, InfrastructureException {
        super(name, header, input, scanner);
        this.itemId = itemId;
        this.rentalService = rentalService;
        try {
            this.item = itemService.getItemById(itemId);
            this.owner = userService.getUserById(item.ownerId());
        } catch (BusinessException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "item.details_load_rejected", "item_id=" + itemId + " error=" + e.getError()));
            throw e;
        } catch (RepositoryException e) {
            Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=rental_form.load item_id=" + itemId + " error=" + e.getError()));
            throw e;
        }
    }

    @Override
    public void show() throws BusinessException, RepositoryException, InfrastructureException {
        System.out.println(getHeader());
        List<String> itemDetails = List.of(
                "name           " + item.itemName(),
                "description    " + item.description(),
                "cost per day   " + item.costPerDay(),
                "status         " + item.status().name().toLowerCase(Locale.ROOT),
                "owner          " + owner.username(),
                "listed         " + item.createdAt()
        );
        itemDetails.forEach(System.out::println);
        System.out.println();

        String renterName = ValidatedInput.ask(
                () -> input.askString("Renter name"),
                UserValidator::validateUsername,
                "User"
        ) ;
        if (renterName == null) return;

        Integer duration = ValidatedInput.ask(
                () -> input.askInt("Number of days", "duration"),
                RentalValidator::validateDuration,
                "Rental"
        ) ;
        if (duration == null) return;

        try {
            rentalService.recordRental(itemId, renterName, duration);
        } catch (InvalidInputException e) {
            String entity;
            if (e.getError().contains("username")) {
                entity = "User";
            } else {
                entity = "Rental";
            }
            Logger.writeLog(new LogLine(Severity.WARN, "validation.failed", "entity=" + entity + " item_id=" + itemId + " error=" + e.getError()));
            throw e;
        } catch (BusinessException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "rental.record_rejected", "item_id=" + itemId + " error=" + e.getError()));
            throw e;
        } catch (RepositoryException e) {
            Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=rental_form.submit item_id=" + itemId + " error=" + e.getError()));
            throw e;
        }

        System.out.println(GREEN + item.itemName() + " rented to " + renterName + " for " + duration + (duration > 1 ? " days." : " day.") + RESET);
    }
}
