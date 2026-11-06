package infrastructure;

import exceptions.DatabaseConnectionException;
import exceptions.RepositoryException;
import repository.SchemaInitializer;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class SQLite implements AutoCloseable {

    private final Connection connection;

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
            SchemaInitializer.initialize(connection);
        } catch (RepositoryException initializationError) {
            try {
                connection.close();
            } catch (SQLException closeError) {
                initializationError.addSuppressed(closeError);
            }
            throw initializationError;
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
