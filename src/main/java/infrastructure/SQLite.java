package infrastructure;

import exceptions.DatabaseConnectionException;
import exceptions.RepositoryException;
import repository.SqlExceptionTranslator;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class SQLite implements AutoCloseable {

    Connection connection;

    public SQLite(Path databasePath) throws RepositoryException {
        this(databasePath, path ->
                DriverManager.getConnection("jdbc:sqlite:" + path));
    }

    SQLite(Path databasePath, ConnectionFactory factory)
            throws RepositoryException {
        try {
            connection = factory.open(databasePath);
        } catch (SQLException e) {
            throw new DatabaseConnectionException("Could not open database: " + databasePath, e);
        }


        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
            }

            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS users (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            username TEXT NOT NULL UNIQUE,
                            password TEXT DEFAULT NULL,
                            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
                        """);
            }

            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS listed_items (
                            item_id INTEGER PRIMARY KEY,
                            owner_id INTEGER NOT NULL REFERENCES users (id),
                            item_name TEXT NOT NULL,
                            description TEXT NOT NULL,
                            cost_per_day REAL NOT NULL CHECK (cost_per_day > 0),
                            status TEXT NOT NULL CHECK (status IN ('available', 'rented', 'unlisted')),
                            created_at TEXT DEFAULT CURRENT_TIMESTAMP);
                        """);
            }

            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS rentals (
                            rental_id INTEGER PRIMARY KEY,
                            item_id INTEGER NOT NULL REFERENCES listed_items (item_id),
                            renter_id INTEGER NOT NULL REFERENCES users (id),
                            start_time TEXT DEFAULT CURRENT_TIMESTAMP,
                            end_time TEXT NOT NULL,
                            returned_at TEXT DEFAULT NULL,
                            status TEXT NOT NULL CHECK (status IN ('active', 'closed')));
                        """);
            }
        } catch (SQLException initializationError) {
            try {
                connection.close();
            } catch (SQLException closeError) {
                initializationError.addSuppressed(closeError);
            }
            throw SqlExceptionTranslator.translateSqlException("Could not initialize database: " + databasePath, initializationError);
        }
    }

    public Connection getConnection() {
        return connection;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    @FunctionalInterface
    interface ConnectionFactory {
        Connection open(Path path) throws SQLException;
    }

}
