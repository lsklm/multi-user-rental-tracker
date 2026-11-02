package domain;

import exceptions.IllegalActionException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ItemStatusTest {
    @Test
    void itemStatusValidStatusChanges() throws IllegalActionException {
        ItemStatus available = ItemStatus.AVAILABLE;
        assertEquals("RENTED", available.startRent().name());
        assertEquals("UNLISTED", available.delist().name());

        ItemStatus rented = ItemStatus.RENTED;
        assertEquals("AVAILABLE", rented.endRent().name());
        assertEquals("UNLISTED", rented.delist().name());

        ItemStatus unlisted = ItemStatus.UNLISTED;
        assertEquals("UNLISTED", unlisted.endRent().name());
        assertEquals("AVAILABLE", unlisted.relist().name());
    }

    @Test
    void itemStatusInvalidStatusChanges() throws IllegalActionException {
        ItemStatus available = ItemStatus.AVAILABLE;
        assertThrows(IllegalActionException.class, available::endRent);
        assertThrows(IllegalActionException.class, available::relist);

        ItemStatus rented = ItemStatus.RENTED;
        assertThrows(IllegalActionException.class, rented::startRent);
        assertThrows(IllegalActionException.class, rented::relist);

        ItemStatus unlisted = ItemStatus.UNLISTED;
        assertThrows(IllegalActionException.class, unlisted::startRent);
        assertThrows(IllegalActionException.class, unlisted::delist);
    }
}
