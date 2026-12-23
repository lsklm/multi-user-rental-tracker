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
import service.ImportService;
import service.ItemService;
import service.RentalService;
import service.UserService;
import transport.ConsoleUI;
import transport.ImportCommand;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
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

            Path importPath = null;

            if (args.length > 0) {
                List<String> arguments = Arrays.asList(args);
                if (arguments.contains("import")) {
                    if ((arguments.indexOf("import") == 0 && args.length == 2) || (arguments.indexOf("import") == 1 && args.length == 3)) {
                        if (!args[args.length - 1].isBlank()) {
                            importPath = Path.of(args[args.length - 1]);
                            if (!Files.isDirectory(importPath)) {
                                System.err.println("Invalid import directory.");
                                return rejectArguments("invalid_import_directory");
                            }
                        } else {
                            System.err.println("Invalid import directory.");
                            return rejectArguments("invalid_import_directory");
                        }
                    } else {
                        return rejectArguments("unsupported_argument_format");
                    }
                } else if (args.length > 1) {
                    return rejectArguments("unsupported_argument_format");
                }
            }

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

                if (importPath != null) {
                    ImportService importService = new ImportService(connection, userRepository, itemRepository, rentalRepository);
                    ImportCommand importCommand = new ImportCommand(importService, importPath);
                    try {
                        return importCommand.run();
                    } catch (BusinessException e) {
                        System.err.println("Unable to import: " + e.getMessage());
                        logFatal(
                                "import.failed",
                                Logger.field("op", "merge.db") + " "
                                        + Logger.field("database", databasePath) + " "
                                        + Logger.field("import_path", importPath) + " "
                                        + Logger.field("error", e.getError()) + " "
                                        + Logger.exceptionContext(e));
                        return 1;
                    } catch (RepositoryException e) {
                        System.err.println("Unable to import due to database error.");
                        logFatal(
                                "import.failed",
                                Logger.field("op", "merge.db") + " "
                                        + Logger.field("database", databasePath) + " "
                                        + Logger.field("import_path", importPath) + " "
                                        + Logger.field("error", e.getError()) + " "
                                        + Logger.exceptionContext(e));
                        return 1;
                    }
                }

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
        if (args.length != 0 && !args[0].equals("import")) {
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

    private static int rejectArguments(String reason) {
        System.err.println("""
                    Invalid arguments. Usage:
                      java -jar rental-tracker.jar
                      java -jar rental-tracker.jar <database>
                      java -jar rental-tracker.jar import <csv-directory>
                      java -jar rental-tracker.jar <database> import <csv-directory>
                    """);
        try {
            Logger.writeLog(new LogLine(Severity.WARN, "cli.invalid_arguments", "reason=" + reason));
        } catch (InfrastructureException e) {
            System.err.println("Unable to write application logs.");
        }
        return 1;
    }
}