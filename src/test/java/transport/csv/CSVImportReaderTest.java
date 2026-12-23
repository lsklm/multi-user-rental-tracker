package transport.csv;

import domain.ImportDatabase;
import domain.ImportRejection;
import exceptions.BusinessException;
import exceptions.ImportException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CSVImportReaderTest {
    @TempDir Path dir;
    private Path users, items, rentals;

    @BeforeEach
    void writeHeaders() throws IOException {
        users = Files.writeString(dir.resolve("users.csv"), "id,username,password,created_at\n");
        items = Files.writeString(dir.resolve("listed_items.csv"),
                "item_id,owner_id,item_name,description,cost_per_day,status,created_at\n");
        rentals = Files.writeString(dir.resolve("rentals.csv"),
                "rental_id,item_id,renter_id,start_time,end_time,returned_at,status\n");
    }

    private ImportDatabase read() throws BusinessException {
        return CSVImportReader.importCSV(users, items, rentals);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "id,username,,created_at\n", "username,id,password,created_at\n"})
    void rejectsMissingOrMisorderedHeaders(String header) throws Exception {
        Files.writeString(users, header);
        var failure = assertThrows(ImportException.class, this::read);
        assertEquals("csv.invalid_header", failure.getError());
        assertTrue(failure.getMessage().contains("users.csv"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"users.csv", "listed_items.csv", "rentals.csv"})
    void distinguishesMissingFileFromUnreadableUtf8(String name) throws Exception {
        Path file = dir.resolve(name);
        Files.delete(file);
        assertEquals("file.not_found", assertThrows(BusinessException.class, this::read).getError());
        Files.write(file, new byte[]{(byte) 0xff});
        assertEquals("file.unreadable", assertThrows(BusinessException.class, this::read).getError());
    }

    @Test
    void skipsWrongWidthsAndInvalidFieldsButRetainsQuotedDataAndBlankSemantics() throws Exception {
        Files.writeString(users, Files.readString(users) + "1,too,few\n2,visitor,,2026-03-01 12:00:00\n");
        Files.writeString(items, Files.readString(items) + """
                1,too,few
                2,2,Drill,red,NaN,available,2026-03-01 12:00:00
                3,2,Drill,red,free,available,2026-03-01 12:00:00
                4,2,Drill,red,Infinity,available,2026-03-01 12:00:00
                5,2,Drill,"Red, ""compact\""",0,AVAILABLE,2026-03-01 12:00:00
                """);
        Files.writeString(rentals, Files.readString(rentals) + """
                1,5,1,2026-03-01 12:00,2026-03-02 12:00,,active,extra
                2,5,1,2026-03-01 12:00,2026-03-02 12:00,,missing
                3,5,1,2026-03-01 12:00,2026-03-02 12:00,,active
                """);
        var data = read();
        assertEquals(List.of(
                new ImportRejection(users, 2, "Incorrect number of columns"),
                new ImportRejection(items, 2, "Incorrect number of columns"),
                new ImportRejection(items, 3, "Invalid decimal in cost_per_day"),
                new ImportRejection(items, 4, "Invalid decimal in cost_per_day"),
                new ImportRejection(items, 5, "Invalid decimal in cost_per_day"),
                new ImportRejection(rentals, 2, "Incorrect number of columns"),
                new ImportRejection(rentals, 3, "Invalid value in status")), data.rejections());
        assertEquals("", data.users().getFirst().data().password());
        assertEquals("Red, \"compact\"", data.items().getFirst().data().description());
        assertNull(data.rentals().getFirst().data().returnedAt());
    }
}
