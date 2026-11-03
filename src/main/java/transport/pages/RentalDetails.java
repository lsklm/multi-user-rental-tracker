package transport.pages;

import domain.*;
import exceptions.BusinessException;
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

    public RentalDetails(String name, String header, int rentalId, RentalService rentalService, ConsoleInput input, Scanner scanner) throws BusinessException {
        super(name, header, input, scanner);
        this.rentalService = rentalService;
        this.rental = rentalService.getRentalById(rentalId);
        // Temporary hardcoded item
        this.item = new Item(2, 1, "Drill", "Cordless hammer drill", 4, "2026-10-28 13:10:00", ItemStatus.RENTED);
        //this.item = ItemService.getItem(rental.itemId());

        //Temporary hardcoded user
        this.renter = new User(1, "liisa");

        setHeader(item.itemName());
    }

    @Override
    public void show() throws BusinessException {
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
            rentalService.confirmReturn(rental.itemId());
            System.out.println(item.itemName() + " returned"); // Temporary
        }
    }

    public void showMenu() {
        System.out.println(ORANGE + "1) Confirm return" + RESET);
        System.out.println(RED + "2) Back to list" + RESET);
    }
}
