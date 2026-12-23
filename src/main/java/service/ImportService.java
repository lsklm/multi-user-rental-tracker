package service;

import domain.*;
import exceptions.*;
import infrastructure.Logger;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;
import transport.csv.CSVImportReader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

import static transport.ConsoleUI.*;

public class ImportService {
    private final Connection connection;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final RentalRepository rentalRepository;

    public ImportService(Connection connection, UserRepository userRepository, ItemRepository itemRepository, RentalRepository rentalRepository) {
        this.connection = connection;
        this.userRepository = userRepository;
        this.itemRepository = itemRepository;
        this.rentalRepository = rentalRepository;
    }

    public ImportResult importDirectory(Path importPath) throws BusinessException, RepositoryException {
        Path usersPath = importPath.resolve("users.csv");
        Path listedItemsPath = importPath.resolve("listed_items.csv");
        Path rentalsPath = importPath.resolve("rentals.csv");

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

        ImportResult result = mergeInTransaction(importDatabase);

        Logger.writeAfterSave(new LogLine(Severity.INFO, "import.completed",
                Logger.field("import_path", importPath) + " "
                        + Logger.field("inserted", result.inserted()) + " "
                        + Logger.field("matched", result.matched()) + " "
                        + Logger.field("rejected", result.rejected())));

        for (ImportRejection rejection : result.rejections()) {
            Logger.writeAfterSave(new LogLine(
                    Severity.WARN,
                    "import.rejected",
                    Logger.field("file", rejection.file().getFileName()) + " "
                            + Logger.field("line", rejection.lineNumber()) + " "
                            + Logger.field("reason", rejection.reason())
            ));
        }
        return result;
    }

    private ImportResult mergeInTransaction(ImportDatabase database) throws BusinessException, RepositoryException {
        try {
            if (!connection.getAutoCommit()) {
                throw new RepositoryException("A transaction is already active", "import.transaction_active");
            }

            connection.setAutoCommit(false);

            try {
                ImportResult result = processRecords(database);

                connection.commit();
                connection.setAutoCommit(true);
                return result;
            } catch (BusinessException | RepositoryException | SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                    connection.setAutoCommit(true);
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database import failed", e, "import.transaction_failed");
        }
    }

    private ImportResult processRecords(ImportDatabase database) throws BusinessException, RepositoryException {

        Map<Integer, Integer> userIdMap = new HashMap<>();
        Map<Integer, Integer> itemIdMap = new HashMap<>();
        List<ImportRejection> rejections = new ArrayList<>(database.rejections());

        int inserted = 0;
        int matched = 0;

        Set<Integer> seenUserIds = new HashSet<>();

        for (ImportRow<User> row : database.users()) {
            ImportState state = ImportState.READ;
            User user = row.data();

            if (!seenUserIds.add(user.id())) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Duplicate source user ID: " + user.id()));
                continue;
            }

            Optional<User> existingUser = userRepository.findByUsername(user.username());

            state = existingUser.isPresent()
                    ? state.match()
                    : state.markNew();

            try {
                UserValidator.validateUsername(user.username());
                TimestampValidator.validate(user.createdAt());
                state = state.validate();

            } catch (InvalidInputException e) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), e.getMessage()));
                continue;

            }

            int localId;

            if (state == ImportState.VALIDATED_MATCHED) {
                localId = existingUser.orElseThrow().id();
                matched++;
            } else {
                localId = userRepository.insertImportedUser(user);
                inserted++;
            }

            state = state.complete();
            userIdMap.put(user.id(), localId);
        }

        Set<Integer> seenItemIds = new HashSet<>();

        for (ImportRow<Item> row : database.items()) {
            ImportState state = ImportState.READ;
            Item item = row.data();

            if (!seenItemIds.add(item.itemId())) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Duplicate source item ID: " + item.itemId()));
                continue;
            }

            Integer localOwnerId = userIdMap.get(item.ownerId());
            if (localOwnerId == null) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Unresolved owner ID: " + item.ownerId()));
                continue;
            }

            Optional<Item> existingItem;

            try {
                existingItem = itemRepository.findMatchingItem(localOwnerId, item.itemName(), item.createdAt());
            } catch (AmbiguousMatchException e) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), e.getMessage()));
                continue;
            }

            state = existingItem.isPresent()
                    ? state.match()
                    : state.markNew();

            try {
                ItemValidator.validateImportItem(item);
                state = state.validate();

            } catch (InvalidInputException e) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), e.getMessage()));
                continue;
            }

            int localId;

            if (state == ImportState.VALIDATED_MATCHED) {
                localId = existingItem.orElseThrow().itemId();
                matched++;
            } else {
                localId = itemRepository.insertImportedItem(item, localOwnerId);
                inserted++;
            }

            state = state.complete();
            itemIdMap.put(item.itemId(), localId);
        }

        Set<Integer> seenRentalIds = new HashSet<>();

        for (ImportRow<Rental> row : database.rentals()) {
            ImportState state = ImportState.READ;
            Rental rental = row.data();

            if (!seenRentalIds.add(rental.rentalId())) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Duplicate source rental ID: " + rental.rentalId()));
                continue;
            }

            Integer localRenterId = userIdMap.get(rental.renterId());
            if (localRenterId == null) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Unresolved renter ID: " + rental.renterId()));
                continue;
            }

            Integer localItemId = itemIdMap.get(rental.itemId());
            if (localItemId == null) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Unresolved item ID: " + rental.itemId()));
                continue;
            }

            Optional<Rental> existingRental;

            try {
                existingRental = rentalRepository.findMatchingRental(localRenterId, localItemId, rental.startTime());
            } catch (AmbiguousMatchException e) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), e.getMessage()));
                continue;
            }

            state = existingRental.isPresent()
                    ? state.match()
                    : state.markNew();

            try {
                RentalValidator.validateImportRental(rental);

                Optional<Item> item = itemRepository.findById(localItemId);

                if (item.isEmpty()) {
                    state = state.reject();
                    rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Local item not found: " + localItemId));
                    continue;
                }
                if (localRenterId.equals(item.get().ownerId())) {
                    state = state.reject();
                    rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Renter ID equals item owner ID: " + localRenterId));
                    continue;
                }

                if (state == ImportState.NEW && rental.status().equals(RentalStatus.ACTIVE) && itemRepository.hasActiveRental(localItemId)) {
                    state = state.reject();
                    rejections.add(new ImportRejection(row.file(), row.lineNumber(), "Item already has an active rental"));
                    continue;
                }

                state = state.validate();

            } catch (InvalidInputException e) {
                state = state.reject();
                rejections.add(new ImportRejection(row.file(), row.lineNumber(), e.getMessage()));
                continue;
            }

            if (state == ImportState.VALIDATED_MATCHED) {
                matched++;
            } else {
                rentalRepository.insertImportedRental(rental, localRenterId, localItemId);
                inserted++;
            }

            state = state.complete();
        }

        return new ImportResult(inserted, matched, rejections);
    }
}
