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
        Path databasePath = resolveDatabasePath(args);

        try (SQLite db = new SQLite(databasePath)) {
            Connection connection = db.getConnection();

            UserRepository userRepository = new UserRepository(connection);
            RentalRepository rentalRepository = new RentalRepository(connection);
            ItemRepository itemRepository = new ItemRepository(connection);
            UserService userService = new UserService(userRepository);
            ItemService itemService = new ItemService(itemRepository, userService);
            RentalService rentalService = new RentalService(itemRepository, rentalRepository, userService);

            ConsoleUI ui = new ConsoleUI(itemService, userService, rentalService);
            ui.run();
        } catch (Exception e) {
            System.out.println("Unable to connect to database: " + databasePath);
            return 1;
        }
        return 0;
    }

    static Path resolveDatabasePath(String[] args) {
        return args.length == 1 ?
                Path.of(args[0]) :
                Path.of("data/rental-tracker.db");
    }
}