package repository;

import domain.User;
import infrastructure.PasswordHasher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SchemaInitializerTest {
    @TempDir
    Path directory;

    @Test
    void initializesSchemaAndForeignKeysWithoutReplacingExistingData() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + directory.resolve("schema.db"))) {
            SchemaInitializer.initialize(connection);
            User owner = new UserRepository(connection).create("owner", new PasswordHasher().hash("password"));

            SchemaInitializer.initialize(connection);

            try (Statement statement = connection.createStatement()) {
                try (ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
                    assertTrue(result.next());
                    assertEquals(1, result.getInt(1));
                }
                try (ResultSet result = statement.executeQuery(
                        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")) {
                    Set<String> tables = new HashSet<>();
                    while (result.next()) {
                        tables.add(result.getString("name"));
                    }
                    assertEquals(Set.of("users", "listed_items", "rentals"), tables);
                }
                try (ResultSet result = statement.executeQuery("SELECT id, username FROM users")) {
                    assertTrue(result.next());
                    assertEquals(owner.id(), result.getInt("id"));
                    assertEquals("owner", result.getString("username"));
                    assertFalse(result.next());
                }
            }
        }
    }
}
