package infrastructure;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class SQLite implements AutoCloseable {

    Connection connection;

    public SQLite() throws SQLException {
        Path databaseFile = Path.of("data/rental-tracker.db");
        connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile);
    }

    public Connection getConnection() {
        return connection;
    }

    @Override
    public void close() throws Exception {
        connection.close();
    }
}
