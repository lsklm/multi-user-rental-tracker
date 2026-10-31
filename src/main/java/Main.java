import infrastructure.SQLite;
import transport.ConsoleUI;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class Main {
    public static void main(String[] args) {

        // Temporary
        Path databasePath = args.length == 1 ? Path.of(args[0]) : Path.of("data/rental-tracker.db");
        try (Connection tempConnection = DriverManager.getConnection("jdbc:sqlite:" + databasePath)) {
            try (Statement statement = tempConnection.createStatement()) {
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE,
                        password TEXT,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)
                    """);
            }
        } catch (SQLException e) {}
        // EOF Temporary

        Connection connection;

        try (SQLite db = new SQLite(databasePath)) {
            connection = db.getConnection();
            ConsoleUI ui = new ConsoleUI(connection);
            ui.run();
        } catch (Exception e) {
            System.out.println("Unable to connect to database.");
            System.exit(1);
        }

    }
}