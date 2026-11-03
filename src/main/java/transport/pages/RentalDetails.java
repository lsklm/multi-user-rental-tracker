package transport.pages;

import domain.*;
import exceptions.BusinessException;
import transport.ConsoleInput;

import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static transport.ConsoleUI.*;

public class RentalDetails extends Page {
    Rental rental;
    Item item;
    User renter;

    public RentalDetails(String name, String header, int rentalId, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        // Temporary hardcoded rental
        this.rental = new Rental(1, 2, 1, "2026-10-28 13:10:00", "2026-10-30 13:10:00", "", RentalStatus.ACTIVE);
        // this.rental = RentalService.getRental(rentalId);
        // Temporary hardcoded item
        this.item = new Item(2, 1, "Drill", "Cordless hammer drill", 4, "2026-10-28 13:10:00", ItemStatus.RENTED);
        //Temporary hardcoded user
        //this.item = ItemService.getItem(rental.itemId());
        this.renter = new User(1, "liisa");
        // this.user = UserService.getUser(rental.ownerId());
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
            System.out.println("Returned"); // Temporary
        }
    }

    public void showMenu() {
        System.out.println(ORANGE + "1) Confirm return" + RESET);
        System.out.println(RED + "2) Back to list" + RESET);
    }
}
