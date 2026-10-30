import infrastructure.SQLite;
import transport.ConsoleUI;

import java.sql.Connection;

public class Main {
    public static void main(String[] args) {
        Connection connection;

        try (SQLite db = new SQLite()) {
            connection = db.getConnection();
            ConsoleUI ui = new ConsoleUI(connection);
            ui.run();
        } catch (Exception e) {
            System.out.println("Unable to connect to database.");
            System.exit(1);
        }

    }
}