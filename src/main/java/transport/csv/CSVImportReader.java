package transport.csv;

import domain.*;
import exceptions.BusinessException;
import exceptions.ImportException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CSVImportReader {
    public static ImportDatabase importCSV(Path usersPath, Path listedItemsPath, Path rentalsPath) throws BusinessException {
        return new ImportDatabase(readUsers(usersPath), readItems(listedItemsPath), readRentals(rentalsPath));
    }

    private static List<ImportRow<User>> readUsers(Path usersPath) throws BusinessException {
        List<ImportRow<User>> users = new ArrayList<>();

        CSVFormat format = CSVFormat.RFC4180.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .get();


        try (Reader reader = Files.newBufferedReader(usersPath, StandardCharsets.UTF_8);
             CSVParser parser = createParser(format, reader, usersPath)
        ) {
            validateHeader(parser, usersPath, List.of("id", "username", "password", "created_at"));

            int currentLine = 1;
            for (CSVRecord record : parser) {
                int userId;
                String username;
                String password;
                String createdAt;
                try {
                    userId = Integer.parseInt(record.get("id"));
                    username = record.get("username");
                    password = record.get("password");
                    createdAt = record.get("created_at");
                } catch (Exception e) {
                    continue;
                }
                users.add(new ImportRow<>(new User(userId, username, password, createdAt), usersPath, currentLine));
                currentLine++;
            }
        } catch (FileNotFoundException e) {
            throw new BusinessException("File not found: " + usersPath, "file.not_found");
        } catch (IOException e) {
            throw new BusinessException("File unreadable: " + usersPath, "file.unreadable");
        }
        return users;
    }

    private static List<ImportRow<Item>> readItems(Path listedItemsPath) throws BusinessException {
        List<ImportRow<Item>> listedItems = new ArrayList<>();

        CSVFormat format = CSVFormat.RFC4180.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .get();

        try (Reader reader = Files.newBufferedReader(listedItemsPath, StandardCharsets.UTF_8);
             CSVParser parser = createParser(format, reader, listedItemsPath)
        ) {
            validateHeader(parser, listedItemsPath, List.of("item_id", "owner_id", "item_name", "description", "cost_per_day", "status", "created_at"));

            int currentLine = 1;
            for (CSVRecord record : parser) {
                int itemId;
                int ownerId;
                String itemName;
                String description;
                float costPerDay;
                ItemStatus status;
                String createdAt;
                try {
                    itemId = Integer.parseInt(record.get("item_id"));
                    ownerId = Integer.parseInt(record.get("owner_id"));
                    itemName = record.get("item_name");
                    description = record.get("description");
                    costPerDay = Float.parseFloat(record.get("cost_per_day"));
                    status = ItemStatus.valueOf(record.get("status").toUpperCase(Locale.ROOT));
                    createdAt = record.get("created_at");
                } catch (Exception e) {
                    continue;
                }
                listedItems.add(new ImportRow<>(new Item(itemId, ownerId, itemName, description, costPerDay, createdAt, status), listedItemsPath, currentLine));
                currentLine++;
            }
        } catch (FileNotFoundException e) {
            throw new BusinessException("File not found: " + listedItemsPath, "file.not_found");
        } catch (IOException e) {
            throw new BusinessException("File unreadable: " + listedItemsPath, "file.unreadable");
        }
        return listedItems;
    }

    private static List<ImportRow<Rental>> readRentals(Path rentalsPath) throws BusinessException {
        List<ImportRow<Rental>> rentals = new ArrayList<>();

        CSVFormat format = CSVFormat.RFC4180.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .get();

        try (Reader reader = Files.newBufferedReader(rentalsPath, StandardCharsets.UTF_8);
             CSVParser parser = createParser(format, reader, rentalsPath)
        ) {
            validateHeader(parser, rentalsPath, List.of("rental_id", "item_id", "renter_id", "start_time", "end_time", "returned_at", "status"));

            int currentLine = 1;
            for (CSVRecord record : parser) {
                int rentalId;
                int itemId;
                int renterId;
                String startTime;
                String endTime;
                String returnedAt;
                RentalStatus status;
                try {
                    rentalId = Integer.parseInt(record.get("rental_id"));
                    itemId = Integer.parseInt(record.get("item_id"));
                    renterId = Integer.parseInt(record.get("renter_id"));
                    startTime = record.get("start_time");
                    endTime = record.get("end_time");
                    returnedAt = record.get("returned_at");
                    if (returnedAt.isBlank()) returnedAt = null;
                    status = RentalStatus.valueOf(record.get("status").toUpperCase(Locale.ROOT));
                } catch (Exception e) {
                    continue;
                }
                rentals.add(new ImportRow<>(new Rental(rentalId, itemId, renterId, startTime, endTime, returnedAt, status), rentalsPath, currentLine));
                currentLine++;
            }
        } catch (FileNotFoundException e) {
            throw new BusinessException("File not found: " + rentalsPath, "file.not_found");
        } catch (IOException e) {
            throw new BusinessException("File unreadable: " + rentalsPath, "file.unreadable");
        }
        return rentals;
    }

    private static CSVParser createParser(CSVFormat format, Reader reader, Path file) throws IOException, ImportException {
        try {
            return format.parse(reader);
        } catch (IllegalArgumentException e) {
            throw new ImportException("Invalid CSV header in " + file.getFileName(), "csv.invalid_header");
        }
    }

    private static void validateHeader(CSVParser parser, Path file, List<String> expectedHeaders) throws ImportException {
        List<String> actualHeaders = parser.getHeaderNames();

        if (!actualHeaders.equals(expectedHeaders)) {
            throw new ImportException("Invalid CSV header in " + file.getFileName(), "csv.invalid_header");
        }
    }
}
