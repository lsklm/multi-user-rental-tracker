package transport.pages;

import domain.*;

import java.util.List;
import java.util.Locale;

public class RentalDetails extends Page {
    Rental rental;
    Item item;
    User renter;

    public RentalDetails(String name, String header, int rentalId) {
        super(name, header);
        // Temporary hardcoded rental
        this.rental = new Rental(1, 2, 1, "2026-10-28 13:10:00", "2026-10-30 13:10:00", "", RentalStatus.ACTIVE);
        // this.rental = RentalService.getRental(rentalId);
        // Temporary hardcoded item
        this.item = new Item(2, 1, "Drill", "Cordless hammer drill", 4, "2026-10-28 13:10:00", ItemStatus.RENTED);
        //Temporary hardcoded user
        //this.item = ItemService.getItem(rental.itemId());
        this.renter = new User(1, "liisa", "", "2026-10-28 13:10:00");
        // this.user = UserService.getUser(rental.ownerId());
        setHeader(item.itemName());
    }

    @Override
    public void show() {
        System.out.println(getHeader());
        List<String> rentalDetails = List.of(
                "renter   " + renter.username(),
                "start    " + rental.startTime(),
                "end      " + rental.endTime(),
                "status   " + rental.status().name().toLowerCase(Locale.ROOT)
        );
        rentalDetails.forEach(System.out::println);
        showMenu();
    }

    public void showMenu() {
        System.out.println("1) Confirm return");
        System.out.println("2) Back to list");
    }
}
