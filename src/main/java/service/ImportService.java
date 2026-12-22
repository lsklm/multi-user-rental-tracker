package service;

import domain.*;
import exceptions.BusinessException;
import exceptions.ImportException;
import exceptions.RepositoryException;
import transport.csv.CSVImportReader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static transport.ConsoleUI.*;

public class ImportService {
    private final Connection connection;
    private final UserService userService;

    public ImportService(Connection connection, UserService userService) {
        this.connection = connection;
        this.userService = userService;
    }

    public List<String> importDirectory(Path importPath) throws BusinessException, RepositoryException {
        Path usersPath = importPath.resolve( "users.csv");
        Path listedItemsPath = importPath.resolve( "listed_items.csv");
        Path rentalsPath = importPath.resolve( "rentals.csv");

        if (!Files.isRegularFile(usersPath)) {
            throw new ImportException("Users CSV is missing.", "users_csv.missing");
        }
        if (!Files.isRegularFile(listedItemsPath)) {
            throw new ImportException("Listed items CSV is missing.", "listed_items_csv.missing");
        }
        if (!Files.isRegularFile(rentalsPath)) {
            throw new ImportException("Rentals CSV is missing.", "rentals_csv.missing");
        }

        ImportDatabase importDatabase = CSVImportReader.importCSV(usersPath, listedItemsPath, rentalsPath);
        Map<Integer, Integer> userIdMap = new HashMap<>();
        Map<Integer, Integer> itemIdMap = new HashMap<>();

        for (ImportRow<User> user : importDatabase.users()) {
            try {
                int existingUserId = userService.getRegisteredUser(user.data().username()).id();
                userIdMap.put(user.data().id(), existingUserId);
                System.out.println(RED + "Exists: " + RESET + user.data().username() + " " + userService.getRegisteredUser(user.data().username()));
            } catch (BusinessException e) {
                System.out.println(ORANGE + "Add: " + RESET + user.data().username() + " " + user.data());
            }
        }

        for (ImportRow<Item> listedItem : importDatabase.items()) {
            Integer localOwnerId = userIdMap.get(listedItem.data().ownerId());

            if (localOwnerId == null) {
                System.out.println(RED + "Invalid owner: " + RESET + listedItem.data());
                continue;
            }

            System.out.println(ORANGE + "Insert: " + RESET + listedItem.data());
        }

        for (ImportRow<Rental> rental : importDatabase.rentals()) {
            Integer localRenterId = userIdMap.get(rental.data().renterId());
            Integer localItemId = itemIdMap.get(rental.data().itemId());

            if (localRenterId == null) {
                System.out.println(RED + "Invalid renter: " + RESET + rental.data());
                continue;
            }

            if (localItemId == null) {
                System.out.println(RED + "Invalid item: " + RESET + rental.data());
                continue;
            }

            System.out.println(ORANGE + "Insert: " + RESET + rental.data());
        }

        return new ArrayList<>();
    }
}
