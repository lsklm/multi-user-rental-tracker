package transport.pages;

import transport.ConsoleInput;

import java.util.Scanner;

public class AddNewRental extends Page {
    public AddNewRental(String name, String header, int itemId, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
    }

    @Override
    public void show() {
        System.out.println(getHeader());
        String renterName = input.askString("Renter name");
        if (renterName == null) return;
        Integer duration = input.askInt("Number of days");
        if (duration == null) return;

        System.out.println("Rental inserted.");
    }
}
