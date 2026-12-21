package service;

import exceptions.BusinessException;
import exceptions.ImportException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

public class ImportService {
    private final Connection connection;

    public ImportService(Connection connection) {
        this.connection = connection;
    }

    public List<String> importDirectory(Path importPath) throws BusinessException {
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

        return new ArrayList<>();
    }
}
