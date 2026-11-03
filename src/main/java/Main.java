import infrastructure.SQLite;
import transport.ConsoleUI;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.function.IntConsumer;

public class Main {
    private Main() {}

    public static void main(String[] args) {
        main(args, System::exit);
    }

    public static void main(String[] args, IntConsumer exit) {
        int exitCode = run(args);
        if (exitCode != 0) {
            exit.accept(exitCode);
        }
    }

    public static int run(String[] args) {
        Path databasePath = args.length == 1 ? Path.of(args[0]) : Path.of("data/rental-tracker.db");

        // Temporary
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
        // End Temporary

        try (SQLite db = new SQLite(databasePath)) {
            Connection connection = db.getConnection();
            ConsoleUI ui = new ConsoleUI(connection);
            ui.run();
        } catch (Exception e) {
            System.out.println("Unable to connect to database.");
            return 1;
        }
        return 0;
    }
}