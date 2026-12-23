import domain.ImportRejection;
import domain.ImportResult;
import exceptions.RepositoryException;
import infrastructure.PasswordHasher;
import infrastructure.SQLite;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import repository.ItemRepository;
import repository.RentalRepository;
import repository.UserRepository;
import service.ImportService;
import service.UserService;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ImportIntegrationTest {
    @TempDir Path dir;
    private Path target, log;
    private String previousLog;
    private SQLite db;
    private Connection connection;
    private ImportService service;

    @BeforeEach
    void setup() throws Exception {
        target = dir.resolve("target.db");
        log = dir.resolve("app.log");
        previousLog = System.setProperty("rental.log.path", log.toString());
        db = new SQLite(target);
        connection = db.getConnection();
        service = new ImportService(connection, new UserRepository(connection),
                new ItemRepository(connection), new RentalRepository(connection));
        execute("INSERT INTO users VALUES (1,'owner','original','2025-01-01 10:00:00')");
        execute("INSERT INTO users VALUES (2,'renter','local','2025-01-02 10:00:00')");
        execute("INSERT INTO listed_items VALUES (1,1,'Saw','local',4,'available','2025-01-01 11:00:00')");
        execute("INSERT INTO rentals VALUES (1,1,2,'2025-01-02 12:00','2025-01-03 12:00','2025-01-02 15:00','closed')");
        export("""
                2,owner,other,2026-01-01 10:00:00
                3,renter,other,2026-01-01 10:00:00
                1,newuser,foreign-hash,2026-01-01 10:00:00
                """, """
                2,2,Saw,changed,9,unlisted,2025-01-01 11:00:00
                1,1,Drill,"Red, portable",0,rented,2026-01-01 10:00:00
                """, """
                2,2,3,2025-01-02 12:00,2025-01-04 12:00,2025-01-03 15:00,closed
                1,1,2,2026-01-02 12:00,2026-01-03 12:00,,active
                """);
    }

    @AfterEach
    void close() throws Exception {
        try {
            System.setProperty("rental.log.path", log.toString());
            if (db != null) db.close();
        } finally {
            if (previousLog == null) System.clearProperty("rental.log.path");
            else System.setProperty("rental.log.path", previousLog);
        }
    }

    private void export(String users, String items, String rentals) throws Exception {
        Files.writeString(dir.resolve("users.csv"), "id,username,password,created_at\n" + users);
        Files.writeString(dir.resolve("listed_items.csv"),
                "item_id,owner_id,item_name,description,cost_per_day,status,created_at\n" + items);
        Files.writeString(dir.resolve("rentals.csv"),
                "rental_id,item_id,renter_id,start_time,end_time,returned_at,status\n" + rentals);
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private List<List<String>> rows(String sql) throws SQLException {
        List<List<String>> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                List<String> row = new ArrayList<>();
                for (int i = 1; i <= result.getMetaData().getColumnCount(); i++) row.add(result.getString(i));
                rows.add(row);
            }
        }
        return rows;
    }

    private List<List<String>> snapshot() throws SQLException {
        var all = rows("SELECT * FROM users ORDER BY id");
        all.addAll(rows("SELECT * FROM listed_items ORDER BY item_id"));
        all.addAll(rows("SELECT * FROM rentals ORDER BY rental_id"));
        return all;
    }

    @Test
    void remapsCollidingIdsAndLeavesAllLocalFieldsUntouched() throws Exception {
        var original = snapshot();
        assertEquals(new ImportResult(3, 4, List.of()), service.importDirectory(dir));
        assertTrue(snapshot().containsAll(original));
        assertEquals(7, snapshot().size());
        assertEquals(List.of(List.of("newuser", "foreign-hash", "Drill", "Red, portable", "0.0", "owner")),
                rows("""
                    SELECT o.username,o.password,i.item_name,i.description,i.cost_per_day,r.username
                    FROM rentals t JOIN listed_items i USING(item_id)
                    JOIN users o ON o.id=i.owner_id JOIN users r ON r.id=t.renter_id
                    WHERE t.status='active' AND t.returned_at IS NULL
                    """));
        assertTrue(rows("PRAGMA foreign_key_check").isEmpty());
        assertFalse(Files.readString(log).contains("foreign-hash"));
    }

    @Test
    void repeatImportReusesEveryRowIncludingActiveRental() throws Exception {
        service.importDirectory(dir);
        var once = snapshot();
        assertEquals(new ImportResult(0, 7, List.of()), service.importDirectory(dir));
        assertEquals(once, snapshot());
    }

    @Test
    void preservesCompatibleHashAndLogin() throws Exception {
        String hash = new PasswordHasher().hash("test-password");
        export("1,visitor," + hash + ",2026-01-01 12:00:00\n", "", "");
        service.importDirectory(dir);
        assertEquals(List.of(List.of(hash)), rows("SELECT password FROM users WHERE username='visitor'"));
        assertEquals("visitor", new UserService(new UserRepository(connection)).login("visitor", "test-password").username());
        assertFalse(Files.readString(log).contains(hash));
    }

    @Test
    void rejectsBadReferencesAndDuplicatesButImportsLaterRowsInOrder() throws Exception {
        export("""
                9,,hidden,2026-01-01 10:00:00
                1,owner,,2026-01-01 10:00:00
                1,ignored,,2026-01-01 10:00:00
                2,renter,,2026-01-01 10:00:00
                """, """
                9,9,Bad,unresolved,1,available,2026-01-01 10:00:00
                8,1,,blank,1,available,2026-01-01 10:00:00
                3,1,New,good,1,rented,2026-01-01 10:00:00
                3,1,Ignored,duplicate,1,rented,2026-01-01 10:00:00
                """, """
                1,3,9,2026-01-01 10:00,2026-01-02 10:00,,active
                2,9,2,2026-01-01 10:00,2026-01-02 10:00,,active
                3,3,1,2026-01-01 10:00,2026-01-02 10:00,,active
                4,3,2,2026-01-01 10:00,2026-01-02 10:00,,closed
                5,3,2,2026-01-01 10:00,2026-01-02 10:00,,active
                5,3,2,2026-01-01 11:00,2026-01-02 10:00,,active
                6,3,2,2026-01-01 12:00,2026-01-02 10:00,,active
                7,3,2,2025-12-01 10:00,2025-12-02 10:00,2025-12-01 11:00,closed
                """);
        var result = service.importDirectory(dir);
        assertEquals(11, result.rejected());
        assertEquals(3, result.inserted());
        assertEquals(2, result.matched());
        assertTrue(result.rejections().contains(new ImportRejection(dir.resolve("listed_items.csv"), 2, "Unresolved owner ID: 9")));
        assertEquals(List.of(List.of("2026-01-01 10:00")), rows("SELECT start_time FROM rentals WHERE status='active'"));
        assertEquals(List.of(List.of("2025-12-01 11:00")), rows("SELECT returned_at FROM rentals WHERE item_id<>1 AND status='closed'"));
        assertEquals(7, snapshot().size());
    }

    @Test
    void rejectsAmbiguousMatchesWithoutChoosingAnArbitraryRow() throws Exception {
        execute("INSERT INTO listed_items SELECT 2,owner_id,'Other',description,cost_per_day,status,created_at FROM listed_items");
        execute("INSERT INTO rentals SELECT 2,item_id,renter_id,start_time,end_time,returned_at,status FROM rentals");
        execute("INSERT INTO listed_items SELECT 3,owner_id,item_name,description,cost_per_day,status,created_at FROM listed_items WHERE item_id=2");
        Files.writeString(dir.resolve("listed_items.csv"), "4,2,Other,test,1,available,2025-01-01 11:00:00\n",
                java.nio.file.StandardOpenOption.APPEND);
        var result = service.importDirectory(dir);
        assertEquals(List.of("Multiple matching items found", "Multiple matching rentals found"),
                result.rejections().stream().map(ImportRejection::reason).toList());
        assertEquals(10, snapshot().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"users", "listed_items", "rentals"})
    void ignoredInsertFailsAndRollsBack(String table) throws Exception {
        execute("CREATE TRIGGER skip BEFORE INSERT ON " + table + " BEGIN SELECT RAISE(IGNORE); END");
        var before = snapshot();
        var error = assertThrows(RepositoryException.class, () -> service.importDirectory(dir));
        assertEquals(table.equals("rentals") ? "sql.insert_failed" : "sql.no_id", error.getError());
        assertEquals(before, snapshot());
        assertTrue(connection.getAutoCommit());
    }

    @ParameterizedTest
    @ValueSource(strings = {"users", "listed_items", "rentals"})
    void databaseFailureRollsBackEarlierWritesAndLogsFailure(String table) throws Exception {
        execute("CREATE TRIGGER fail BEFORE INSERT ON " + table + " BEGIN SELECT RAISE(ABORT,'forced'); END");
        var before = snapshot();
        assertEquals(1, Main.run(new String[]{target.toString(), "import", dir.toString()}));
        assertEquals(before, snapshot());
        String events = Files.readString(log);
        assertTrue(events.contains("import.failed"));
        assertTrue(events.contains("db.sql_error"));
        assertFalse(events.contains("import.completed"));
        assertFalse(events.contains("foreign-hash"));
    }

    @Test
    void refusesToCommitAnExistingTransaction() throws Exception {
        connection.setAutoCommit(false);
        try {
            var error = assertThrows(RepositoryException.class, () -> service.importDirectory(dir));
            assertEquals("import.transaction_active", error.getError());
            assertFalse(connection.getAutoCommit());
        } finally {
            connection.rollback();
            connection.setAutoCommit(true);
        }
    }

    @Test
    void preservesOriginalFailureIfSqliteAlreadyRolledBack() throws Exception {
        execute("CREATE TRIGGER fail BEFORE INSERT ON rentals BEGIN SELECT RAISE(ROLLBACK,'forced'); END");
        var before = snapshot();
        var error = assertThrows(RepositoryException.class, () -> service.importDirectory(dir));
        assertEquals("db.sql_error", error.getError());
        assertInstanceOf(SQLException.class, error.getSuppressed()[0]);
        assertEquals(before, snapshot());
    }

    @Test
    void reportsMissingLocalItemIfTriggerRemovedIt() throws Exception {
        execute("CREATE TRIGGER remove_item AFTER INSERT ON listed_items BEGIN DELETE FROM listed_items WHERE item_id=NEW.item_id; END");
        var result = service.importDirectory(dir);
        assertEquals(1, result.rejected());
        assertTrue(result.rejections().getFirst().reason().startsWith("Local item not found"));
        assertEquals(1, rows("SELECT * FROM rentals").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"users.csv", "listed_items.csv", "rentals.csv"})
    void missingCsvFailsBeforeWriting(String file) throws Exception {
        Files.delete(dir.resolve(file));
        var before = snapshot();
        assertEquals(1, Main.run(new String[]{target.toString(), "import", dir.toString()}));
        assertTrue(Files.readString(log).contains("import.failed"));
        assertEquals(before, snapshot());
    }

    @Test
    void printsTotalsAndLogsCsvErrorsWithoutCredentials() throws Exception {
        Files.writeString(dir.resolve("users.csv"), "bad,extra,secret-value,2025-01-01 10:00:00\n",
                java.nio.file.StandardOpenOption.APPEND);
        var output = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (var capture = new PrintStream(output)) {
            System.setOut(capture);
            assertEquals(0, Main.run(new String[]{"import", dir.toString()},
                    path -> DriverManager.getConnection("jdbc:sqlite:" + target)));
        } finally {
            System.setOut(original);
        }
        String report = output.toString();
        assertTrue(report.contains("Inserted: 3"));
        assertTrue(report.contains("Matched: 4"));
        assertTrue(report.contains("Rejected: 1"));
        assertTrue(report.contains("users.csv:5 - Invalid integer in id"));
        String events = Files.readString(log);
        assertTrue(events.contains("import.completed"));
        assertTrue(events.contains("inserted=3 matched=4 rejected=1"));
        assertTrue(events.contains("import.rejected"));
        assertTrue(events.contains("file=users.csv line=5 reason=Invalid integer in id"));
        assertFalse((events + report).contains("secret-value"));
    }

    @Test
    void invalidArgumentsNeverOpenDatabaseEvenIfLoggingFails() throws Exception {
        SQLite.ConnectionFactory unexpected = path -> fail("Opened database for invalid arguments");
        for (String[] args : List.of(new String[]{"import"}, new String[]{"import", " "},
                new String[]{"import", dir.resolve("missing").toString()}, new String[]{"db", "import"},
                new String[]{"db", "extra", "import"}, new String[]{"db", "extra"})) {
            assertEquals(1, Main.run(args, unexpected));
        }
        assertTrue(Files.readString(log).contains("cli.invalid_arguments"));
        System.setProperty("rental.log.path", dir.toString());
        assertEquals(1, Main.run(new String[]{"import"}, unexpected));
    }

    @Test
    void emptyArgumentsUseDefaultDatabase() {
        assertEquals(1, Main.run(new String[0], path -> {
            assertEquals(Main.resolveDatabasePath(new String[0]), path);
            throw new SQLException("offline");
        }));
    }

    @Test
    void translatesClosedConnectionFailures() throws Exception {
        try (Connection offline = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            var items = new ItemRepository(offline);
            var rentals = new RentalRepository(offline);
            var importer = new ImportService(offline, new UserRepository(offline), items, rentals);
            offline.close();
            assertEquals("import.transaction_failed",
                    assertThrows(RepositoryException.class, () -> importer.importDirectory(dir)).getError());
            assertEquals("db.sql_error", assertThrows(RepositoryException.class,
                    () -> items.findMatchingItem(1, "Saw", "2025-01-01 11:00:00")).getError());
            assertEquals("db.sql_error", assertThrows(RepositoryException.class,
                    () -> rentals.findMatchingRental(2, 1, "2025-01-02 12:00")).getError());
        }
    }
}
