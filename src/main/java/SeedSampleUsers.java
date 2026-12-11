import exceptions.InfrastructureException;
import exceptions.InvalidInputException;
import exceptions.RepositoryException;
import infrastructure.SQLite;
import service.SampleUserSeeder;

import java.io.Console;
import java.nio.file.Path;
import java.sql.SQLException;

public class SeedSampleUsers {
    public static void main(String[] args) throws SQLException, RepositoryException, InfrastructureException, InvalidInputException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Provide the database path");
        }
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("An interactive console is required");
        }
        try (SQLite database = new SQLite(Path.of(args[0]))) {
            SampleUserSeeder.seed(database.getConnection(),
                    username -> console.readPassword("Choose a password for %s: ", username));
        }
        console.writer().println("Sample users are ready.");
    }
}
