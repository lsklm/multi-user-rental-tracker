package transport.pages;

import exceptions.BusinessException;
import transport.ConsoleInput;

import java.util.Scanner;

public class ListAnItem extends Page {
    ConsoleInput input;

    public ListAnItem(String name, String header, ConsoleInput input, Scanner scanner) {
        super(name, header, input, scanner);
        this.input = input;
    }

    @Override
    public void show() throws BusinessException {
        System.out.println(getHeader());
        String itemName = input.askString("Name");
        if (itemName == null) return;
        String description = input.askString("Description");
        if (description == null) return;
        Float costPerDay = input.askFloat("Cost per day");
        if (costPerDay == null) return;

        // ItemService.addItem(itemName, description, costPerDay);
    }
}
