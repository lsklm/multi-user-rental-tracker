package infrastructure;

import domain.LogLine;
import domain.Severity;
import exceptions.DatabaseConnectionException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import repository.SchemaInitializer;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class SQLite implements AutoCloseable {
    private final Path databasePath;
    private final Connection connection;

    public SQLite(Path databasePath) throws RepositoryException, InfrastructureException {
        this(databasePath, path ->
                DriverManager.getConnection("jdbc:sqlite:" + path));
    }

    public SQLite(Path databasePath, ConnectionFactory factory)
            throws RepositoryException, InfrastructureException {
        this.databasePath = databasePath;
        try {
            connection = factory.open(databasePath);
        } catch (SQLException e) {
            throw new DatabaseConnectionException("Could not open database: " + databasePath, e, "db.cannot_open");
        }

        try {
            Logger.writeLog(new LogLine(Severity.INFO, "connection.opened", "database=" + databasePath));
            SchemaInitializer.initialize(connection);
        } catch (InfrastructureException | RepositoryException startupError) {
            try {
                close();
            } catch (InfrastructureException | SQLException closeError) {
                startupError.addSuppressed(closeError);
            }
            throw startupError;
        }
    }

    public Connection getConnection() {
        return connection;
    }

    @Override
    public void close() throws SQLException, InfrastructureException {
        connection.close();
        Logger.writeLog(new LogLine(Severity.INFO, "connection.closed", "database=" + databasePath));
    }

    @FunctionalInterface
    public interface ConnectionFactory {
        Connection open(Path path) throws SQLException;
    }

}
