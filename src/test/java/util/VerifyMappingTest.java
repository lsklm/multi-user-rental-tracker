package util;

import exceptions.MappingException;
import infrastructure.SQLite;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class VerifyMappingTest {

    @TempDir
    Path tempDir;

    @Test
    void requiredTextRejectsNull() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT NULL AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredText(result, "value"));
        }
    }

    @Test
    void requiredIntRejectsNull() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT NULL AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredInt(result, "value"));
        }
    }

    @Test
    void requiredIntRejectsGreaterThanMaxInteger() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT 2147483648 AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredInt(result, "value"));
        }
    }

    @Test
    void requiredIntRejectsLessThanMinInteger() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT -2147483649 AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredInt(result, "value"));
        }
    }

    @Test
    void requiredIntRejectsDecimal() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT 1.5 AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredInt(result, "value"));
        }
    }

    @Test
    void requiredFloatRejectsNull() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT NULL AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredNonNegativeFloat(result, "value"));
        }
    }

    @Test
    void requiredFloatRejectsNegative() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT -1 AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredNonNegativeFloat(result, "value"));
        }
    }

    @Test
    void requiredFloatRejectsInfinite() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT 1e100 AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.requiredNonNegativeFloat(result, "value"));
        }
    }

    @Test
    void nullableTextRejectsNumber() throws Exception {
        try (SQLite db = new SQLite(tempDir.resolve("mapping.db"));
             Statement statement = db.getConnection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT 42 AS value")) {

            assertTrue(result.next());

            assertThrows(MappingException.class,
                    () -> VerifyMapping.nullableText(result, "value"));
        }
    }
}