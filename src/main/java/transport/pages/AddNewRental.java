package transport.pages;

import domain.Item;
import domain.User;
import exceptions.BusinessException;
import exceptions.IllegalActionException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleInput;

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


    public AddNewRental(String name, String header, int itemId, ItemService itemService, UserService userService, RentalService rentalService, ConsoleInput input, Scanner scanner) throws IllegalActionException, RepositoryException, UserNotFoundException {
        super(name, header, input, scanner);
        this.itemId = itemId;
        this.rentalService = rentalService;
        this.item = itemService.getItemById(itemId);
        this.owner = userService.getUserById(item.ownerId());
    }

    @Override
    public void show() throws BusinessException, RepositoryException {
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
        String renterName = input.askString("Renter name");
        if (renterName == null) return;
        Integer duration = input.askInt("Number of days");
        if (duration == null) return;

        rentalService.recordRental(itemId, renterName, duration);

        System.out.println(GREEN + item.itemName() + " rented to " + renterName + " for " + duration + (duration > 1 ? " days." : " day.") + RESET);
    }
}
