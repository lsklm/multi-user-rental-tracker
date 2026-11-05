package transport.pages;

import exceptions.BusinessException;
import exceptions.RepositoryException;
import service.RentalService;
import transport.ConsoleInput;

import java.util.Scanner;

import static transport.ConsoleUI.GREEN;
import static transport.ConsoleUI.RESET;

public class AddNewRental extends Page {
    private final RentalService rentalService;
    private final int itemId;

    public AddNewRental(String name, String header, int itemId, RentalService rentalService, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.itemId = itemId;
        this.rentalService = rentalService;
    }

    @Override
    public void show() throws BusinessException, RepositoryException {
        System.out.println(getHeader());
        String renterName = input.askString("Renter name");
        if (renterName == null) return;
        Integer duration = input.askInt("Number of days");
        if (duration == null) return;

        rentalService.recordRental(itemId, renterName, duration);

        System.out.println(GREEN + "Rental added." + RESET);
    }
}
