package transport.pages;

import domain.*;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import infrastructure.Logger;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleInput;

import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static transport.ConsoleUI.*;

public class RentalDetails extends Page {
    private final RentalService rentalService;
    private final Rental rental;
    private final Item item;
    private final User renter;

    public RentalDetails(String name, String header, int rentalId, ItemService itemService, UserService userService, RentalService rentalService, ConsoleInput input, Scanner scanner) throws BusinessException, RepositoryException, InfrastructureException {
        super(name, header, input, scanner);
        this.rentalService = rentalService;
        try {
            this.rental = rentalService.getRentalById(rentalId);
            this.item = itemService.getItemById(rental.itemId());
            this.renter = userService.getUserById(rental.renterId());
        } catch (BusinessException e) {
            Logger.writeLog(new LogLine(Severity.WARN, "rental.load_rejected", "rental_id=" + rentalId + " error=" + e.getError()));
            throw e;
        } catch (RepositoryException e) {
            Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=rental.load rental_id=" + rentalId + " error=" + e.getError()));
            throw e;
        }

        setHeader(item.itemName());
    }

    @Override
    public void show() throws BusinessException, RepositoryException, InfrastructureException {
        System.out.println(getHeader());
        List<String> rentalDetails = List.of(
                "renter   " + renter.username(),
                "start    " + rental.startTime(),
                "end      " + rental.endTime(),
                "status   " + rental.status().name().toLowerCase(Locale.ROOT)
        );
        rentalDetails.forEach(System.out::println);
        showMenu();
        Integer userChoice = input.askInt(2);
        if (userChoice == null) return;
        if (userChoice == 1) {
            try {
                rentalService.confirmReturn(rental.rentalId());
                System.out.println(GREEN + item.itemName() + " returned" + RESET);
            } catch (BusinessException e) {
                Logger.writeLog(new LogLine(Severity.WARN, "rental.return_rejected", "rental_id=" + rental.rentalId() + " item_id=" + rental.itemId() + " error=" + e.getError()));
                throw e;
            } catch (RepositoryException e) {
                Logger.writeLog(new LogLine(Severity.ERROR, "db.query", "op=rental.return rental_id=" + rental.rentalId() + " item_id=" + rental.itemId() + " error=" + e.getError()));
                throw e;
            }
        }
    }

    public void showMenu() {
        System.out.println(ORANGE + "1) Confirm return" + RESET);
        System.out.println(RED + "2) Back to list" + RESET);
    }
}
