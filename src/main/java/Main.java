import domain.LogLine;
import domain.Severity;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import infrastructure.SQLite;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleUI;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.function.Function;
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
        return run(args, path ->
                DriverManager.getConnection("jdbc:sqlite:" + path));
    }

    static int run(String[] args, SQLite.ConnectionFactory factory) {
        return run(args, factory, null);
    }

    static int run(
            String[] args,
            SQLite.ConnectionFactory factory,
            Function<String, char[]> passwordReader
    ) {
        try {
            Path databasePath = resolveDatabasePath(args);
            SQLite database;

            try {
                database = new SQLite(databasePath, factory);
            } catch (RepositoryException e) {
                System.err.println("Unable to start database: " + databasePath);
                System.err.println(e.getMessage());
                logFatal(
                        "db.error",
                        Logger.field("op", "database.start") + " "
                                + Logger.field("database", databasePath) + " "
                                + Logger.field("error", e.getError()) + " "
                                + Logger.exceptionContext(e)
                );
                return 1;
            } catch (InfrastructureException e) {
                System.err.println("Unable to write application logs.");
                return 1;
            }

            try (SQLite db = database) {
                Connection connection = db.getConnection();

                UserRepository userRepository = new UserRepository(connection);
                RentalRepository rentalRepository = new RentalRepository(connection);
                ItemRepository itemRepository = new ItemRepository(connection);
                UserService userService = new UserService(userRepository);
                ItemService itemService = new ItemService(itemRepository, userService);
                RentalService rentalService = new RentalService(itemRepository, rentalRepository, userService, itemService);

                ConsoleUI ui = passwordReader == null
                        ? new ConsoleUI(itemService, userService, rentalService)
                        : new ConsoleUI(
                        itemService,
                        userService,
                        rentalService,
                        passwordReader
                );
                ui.run();
                return 0;
            } catch (SQLException e) {
                System.err.println("Unable to close the database");
                logFatal(
                        "db.error",
                        Logger.field("op", "database.close") + " "
                                + Logger.field("database", databasePath) + " "
                                + Logger.field("sql_state", e.getSQLState()) + " "
                                + Logger.field("vendor_code", e.getErrorCode()) + " "
                                + Logger.exceptionContext(e)
                );
                return 1;
            } catch (InfrastructureException e) {
                System.err.println("Unable to write application logs.");
                return 1;
            } catch (BusinessException e) {
                System.err.println(e.getMessage());
                return 1;
            } catch (RepositoryException e) {
                System.err.println("Unable to complete the database operation.");
                return 1;
            }
        } catch (RuntimeException e) {
            System.err.println("An unexpected error occurred.");
            logFatal(
                    "app.unexpected",
                    Logger.field("op", "application.run") + " "
                            + Logger.exceptionContext(e)
            );
            return 1;
        }
    }

    static Path resolveDatabasePath(String[] args) {
        if (args.length != 0) {
            return Path.of(args[0]);
        }

        String databasePath = System.getenv("DATABASE_PATH");
        if (databasePath == null || databasePath.isBlank()) {
                databasePath = "data/rental-tracker.db";
        }

        return Path.of(databasePath);
    }

    private static void logFatal(String event, String details) {
        try {
            Logger.writeLog(new LogLine(Severity.ERROR, event, details));
        } catch (InfrastructureException logError) {
            System.err.println("Unable to write the error log.");
        }
    }
}