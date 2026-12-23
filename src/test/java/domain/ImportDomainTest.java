package domain;

import exceptions.IllegalActionException;
import exceptions.InvalidInputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static domain.ImportState.*;
import static org.junit.jupiter.api.Assertions.*;

class ImportDomainTest {
    private static final String START = "2026-03-02 12:00";
    private static final String END = "2026-03-03 12:00";

    @Test
    void onlyValidatedRowsCanComplete() throws Exception {
        assertEquals(REUSED, READ.match().validate().complete());
        assertEquals(INSERTED, READ.markNew().validate().complete());
        assertEquals(REJECTED, MATCHED.reject());
        assertThrows(IllegalActionException.class, NEW::complete);
        assertThrows(IllegalActionException.class, READ::validate);
    }

    @ParameterizedTest
    @EnumSource(value = ImportState.class, names = {"INSERTED", "REUSED", "REJECTED"})
    void terminalStatesCannotTransition(ImportState terminal) {
        assertThrows(IllegalActionException.class, terminal::match);
        assertThrows(IllegalActionException.class, terminal::markNew);
        assertThrows(IllegalActionException.class, terminal::validate);
        assertThrows(IllegalActionException.class, terminal::complete);
        assertThrows(IllegalActionException.class, terminal::reject);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void onlyOptionalTimestampsAllowBlanks(String blank) throws Exception {
        assertNull(TimestampValidator.validateRentalTimestamp(blank, true));
        assertThrows(InvalidInputException.class, () -> TimestampValidator.validateRentalTimestamp(blank, false));
        assertThrows(InvalidInputException.class, () -> TimestampValidator.validate(blank));
    }

    @Test
    void rejectsImpossibleDatesAndWrongPrecision() {
        assertThrows(InvalidInputException.class, () -> TimestampValidator.validate("2025-02-29 12:00:00"));
        assertThrows(InvalidInputException.class, () -> TimestampValidator.validateRentalTimestamp(START + ":00", false));
    }

    @Test
    void missingStatusesAreRejected() {
        var item = new Item(4, 1, "Saw", "Red", 0, START + ":00", null);
        assertThrows(InvalidInputException.class, () -> ItemValidator.validateImportItem(item));
        assertInvalidRental(END, null, null, "status");
    }

    @Test
    void checksChronologyAndActiveReturnRules() {
        assertInvalidRental(START, null, RentalStatus.ACTIVE, "end_time");
        assertInvalidRental(END, START, RentalStatus.ACTIVE, "returned_at");
        assertInvalidRental(END, "2026-03-01 12:00", RentalStatus.CLOSED, "returned_at");
    }

    private void assertInvalidRental(String end, String returned, RentalStatus status, String field) {
        var rental = new Rental(7, 4, 2, START, end, returned, status);
        var error = assertThrows(InvalidInputException.class, () -> RentalValidator.validateImportRental(rental));
        assertEquals(field, error.getField());
    }

    @Test
    void diagnosticStringsDistinguishSourceIdsAndReferences() {
        var item = new Item(4, 1, "Saw", "Red", 0, START + ":00", ItemStatus.RENTED);
        var rental = new Rental(7, 4, 2, START, END, null, RentalStatus.ACTIVE);
        assertTrue(item.toString().contains("item_id=4, owner_id=1"));
        assertTrue(rental.toString().contains("rental_id=7, item_id=4, renter_id=2"));
    }
}
