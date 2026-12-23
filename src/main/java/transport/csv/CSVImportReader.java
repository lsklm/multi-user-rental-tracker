package transport.csv;

import domain.*;
import exceptions.BusinessException;
import exceptions.ImportException;
import exceptions.InvalidInputException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class CSVImportReader {
    private CSVImportReader() {}

    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .get();

    public static ImportDatabase importCSV(Path usersPath, Path listedItemsPath, Path rentalsPath) throws BusinessException {
        ImportParsingResult<User> users = readUsers(usersPath);
        ImportParsingResult<Item> items = readItems(listedItemsPath);
        ImportParsingResult<Rental> rentals = readRentals(rentalsPath);
        Stream<ImportRejection> rejections = Stream.concat(users.rejections().stream(), items.rejections().stream());
        rejections = Stream.concat(rejections, rentals.rejections().stream());
        return new ImportDatabase(users.records(), items.records(), rentals.records(), rejections.toList());
    }

    private static ImportParsingResult<User> readUsers(Path usersPath) throws BusinessException {
        List<ImportRow<User>> users = new ArrayList<>();
        List<ImportRejection> rejections = new ArrayList<>();

        try (Reader reader = Files.newBufferedReader(usersPath, StandardCharsets.UTF_8);
             CSVParser parser = createParser(reader, usersPath)
        ) {
            validateHeader(parser, usersPath, List.of("id", "username", "password", "created_at"));

            for (CSVRecord record : parser) {
                if (!record.isConsistent()) {
                    rejections.add(new ImportRejection(usersPath, parser.getCurrentLineNumber(), "Incorrect number of columns"));
                    continue;
                }

                int userId;
                String username;
                String password;
                String createdAt;
                try {
                    userId = parseInt(record, "id");
                    username = record.get("username");
                    password = record.get("password");
                    createdAt = record.get("created_at");
                } catch (InvalidInputException e) {
                    rejections.add(new ImportRejection(usersPath, parser.getCurrentLineNumber(), e.getMessage()));
                    continue;
                }
                users.add(new ImportRow<>(new User(userId, username, password, createdAt), usersPath, parser.getCurrentLineNumber()));
            }
        } catch (NoSuchFileException e) {
            throw new BusinessException("File not found: " + usersPath, "file.not_found");
        } catch (IOException e) {
            throw new BusinessException("File unreadable: " + usersPath, "file.unreadable");
        }
        return new ImportParsingResult<>(users, rejections);
    }

    private static ImportParsingResult<Item> readItems(Path listedItemsPath) throws BusinessException {
        List<ImportRow<Item>> listedItems = new ArrayList<>();
        List<ImportRejection> rejections = new ArrayList<>();

        try (Reader reader = Files.newBufferedReader(listedItemsPath, StandardCharsets.UTF_8);
             CSVParser parser = createParser(reader, listedItemsPath)
        ) {
            validateHeader(parser, listedItemsPath, List.of("item_id", "owner_id", "item_name", "description", "cost_per_day", "status", "created_at"));

            for (CSVRecord record : parser) {
                if (!record.isConsistent()) {
                    rejections.add(new ImportRejection(listedItemsPath, parser.getCurrentLineNumber(), "Incorrect number of columns"));
                    continue;
                }

                int itemId;
                int ownerId;
                String itemName;
                String description;
                float costPerDay;
                ItemStatus status;
                String createdAt;
                try {
                    itemId = parseInt(record, "item_id");
                    ownerId = parseInt(record, "owner_id");
                    itemName = record.get("item_name");
                    description = record.get("description");
                    costPerDay = parseFloat(record, "cost_per_day");
                    status = parseEnum(record, "status", ItemStatus.class);
                    createdAt = record.get("created_at");
                } catch (InvalidInputException e) {
                    rejections.add(new ImportRejection(listedItemsPath, parser.getCurrentLineNumber(), e.getMessage()));
                    continue;
                }
                listedItems.add(new ImportRow<>(new Item(itemId, ownerId, itemName, description, costPerDay, createdAt, status), listedItemsPath, parser.getCurrentLineNumber()));
            }
        } catch (NoSuchFileException e) {
            throw new BusinessException("File not found: " + listedItemsPath, "file.not_found");
        } catch (IOException e) {
            throw new BusinessException("File unreadable: " + listedItemsPath, "file.unreadable");
        }
        return new ImportParsingResult<>(listedItems, rejections);
    }

    private static ImportParsingResult<Rental> readRentals(Path rentalsPath) throws BusinessException {
        List<ImportRow<Rental>> rentals = new ArrayList<>();
        List<ImportRejection> rejections = new ArrayList<>();

        try (Reader reader = Files.newBufferedReader(rentalsPath, StandardCharsets.UTF_8);
             CSVParser parser = createParser(reader, rentalsPath)
        ) {
            validateHeader(parser, rentalsPath, List.of("rental_id", "item_id", "renter_id", "start_time", "end_time", "returned_at", "status"));

            for (CSVRecord record : parser) {
                if (!record.isConsistent()) {
                    rejections.add(new ImportRejection(rentalsPath, parser.getCurrentLineNumber(), "Incorrect number of columns"));
                    continue;
                }

                int rentalId;
                int itemId;
                int renterId;
                String startTime;
                String endTime;
                String returnedAt;
                RentalStatus status;
                try {
                    rentalId = parseInt(record, "rental_id");
                    itemId = parseInt(record, "item_id");
                    renterId = parseInt(record, "renter_id");
                    startTime = record.get("start_time");
                    endTime = record.get("end_time");
                    returnedAt = record.get("returned_at");
                    if (returnedAt.isBlank()) returnedAt = null;
                    status = parseEnum(record, "status", RentalStatus.class);
                } catch (InvalidInputException e) {
                    rejections.add(new ImportRejection(rentalsPath, parser.getCurrentLineNumber(), e.getMessage()));
                    continue;
                }
                rentals.add(new ImportRow<>(new Rental(rentalId, itemId, renterId, startTime, endTime, returnedAt, status), rentalsPath, parser.getCurrentLineNumber()));
            }
        } catch (NoSuchFileException e) {
            throw new BusinessException("File not found: " + rentalsPath, "file.not_found");
        } catch (IOException e) {
            throw new BusinessException("File unreadable: " + rentalsPath, "file.unreadable");
        }
        return new ImportParsingResult<>(rentals, rejections);
    }

    private static CSVParser createParser(Reader reader, Path file) throws IOException, ImportException {
        try {
            return FORMAT.parse(reader);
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

    private static int parseInt(CSVRecord record, String field) throws InvalidInputException {
        try {
            return Integer.parseInt(record.get(field));
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Invalid integer in " + field, field, "csv.invalid_integer");
        }
    }

    private static float parseFloat(CSVRecord record, String field) throws InvalidInputException {
        try {
            float decimal = Float.parseFloat(record.get(field));
            if (!Float.isFinite(decimal)) {
                throw new NumberFormatException();
            }
            return decimal;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Invalid decimal in " + field, field, "csv.invalid_decimal");
        }
    }

    private static <E extends Enum<E>> E parseEnum(CSVRecord record, String field, Class<E> enumType) throws InvalidInputException {
        try {
            return Enum.valueOf(enumType, record.get(field).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException("Invalid value in " + field, field, "csv.invalid_enum");
        }
    }
}
