package repository;

import domain.Item;
import domain.ItemStatus;
import domain.Rental;
import domain.RentalStatus;
import exceptions.AmbiguousMatchException;
import exceptions.MappingException;
import exceptions.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static util.VerifyMapping.*;

public class RentalRepository {
    private final Connection connection;

    public RentalRepository(Connection connection) {
        this.connection = connection;
    }

    public Optional<Rental> findById(int rentalId) throws RepositoryException {
        String sql = """
                SELECT rental_id, item_id, renter_id, start_time, end_time, returned_at, status
                FROM rentals
                WHERE rental_id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, rentalId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapRental(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find rental by id", exception);
        }
    }

    public List<Rental> findActiveByOwner(int ownerId) throws RepositoryException {
        String sql = """
                SELECT r.rental_id, r.item_id, r.renter_id, r.start_time, r.end_time,
                       r.returned_at, r.status
                FROM rentals r
                JOIN listed_items i ON i.item_id = r.item_id
                WHERE i.owner_id = ? AND LOWER(r.status) = 'active'
                ORDER BY r.end_time, r.rental_id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId);
            try (ResultSet result = statement.executeQuery()) {
                List<Rental> rentals = new ArrayList<>();
                while (result.next()) {
                    rentals.add(mapRental(result));
                }
                return List.copyOf(rentals);
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find active rentals", exception);
        }
    }

    public Rental createAndRentItem(Rental rental, ItemStatus newItemStatus) throws RepositoryException {
        return inTransaction("create rental", () -> {
            String insertSql = """
                    INSERT INTO rentals (item_id, renter_id, start_time, end_time, returned_at, status)
                    VALUES (?, ?, ?, ?, ?, ?)
                    RETURNING rental_id
                    """;
            int rentalId;
            try (PreparedStatement statement = connection.prepareStatement(
                    insertSql)) {
                statement.setInt(1, rental.itemId());
                statement.setInt(2, rental.renterId());
                statement.setString(3, rental.startTime());
                statement.setString(4, rental.endTime());
                statement.setString(5, rental.returnedAt());
                statement.setString(6, rental.status().name().toLowerCase(Locale.ROOT));

                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        throw new SQLException("Creating rental did not return an id");
                    }
                    rentalId = requiredInt(result, "rental_id");
                }
            }
            updateItemStatus(rental.itemId(), newItemStatus);
            return new Rental(
                    rentalId,
                    rental.itemId(),
                    rental.renterId(),
                    rental.startTime(),
                    rental.endTime(),
                    rental.returnedAt(),
                    rental.status());
        });
    }

    public void closeRentalAndReturnItem(Rental rental, String returnedAt, ItemStatus newItemStatus) throws RepositoryException {
        inTransaction("close rental", () -> {
            String sql = """
                    UPDATE rentals
                    SET returned_at = ?, status = 'closed'
                    WHERE rental_id = ? AND LOWER(status) = 'active'
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, returnedAt);
                statement.setInt(2, rental.rentalId());
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Rental is no longer active");
                }
            }
            updateItemStatus(rental.itemId(), newItemStatus);
            return null;
        });
    }

    private void updateItemStatus(int itemId, ItemStatus status) throws SQLException {
        String sql = "UPDATE listed_items SET status = ? WHERE item_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name().toLowerCase(Locale.ROOT));
            statement.setInt(2, itemId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Updating item status did not update exactly one row");
            }
        }
    }

    private <T> T inTransaction(String operation, SqlWork<T> work) throws RepositoryException {
        boolean originalAutoCommit;
        try {
            originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not " + operation, exception);
        }

        T result = null;
        Exception failure = null;
        try {
            result = work.run();
            connection.commit();
        } catch (SQLException exception) {
            rollback(exception);
            failure = SqlExceptionTranslator.translateSqlException("Could not " + operation, exception);
        } catch (RuntimeException | MappingException exception) {
            rollback(exception);
            failure = exception;
        }

        try {
            connection.setAutoCommit(originalAutoCommit);
        } catch (SQLException exception) {
            if (failure == null) {
                failure = SqlExceptionTranslator.translateSqlException("Could not restore database connection", exception);
            } else {
                failure.addSuppressed(exception);
            }
        }

        if (failure instanceof RepositoryException repositoryFailure) {
            throw repositoryFailure;
        }
        if (failure instanceof RuntimeException runtimeFailure) {
            throw runtimeFailure;
        }
        return result;
    }

    private void rollback(Exception cause) {
        try {
            connection.rollback();
        } catch (SQLException exception) {
            cause.addSuppressed(exception);
        }
    }

    private Rental mapRental(ResultSet result) throws SQLException, MappingException {
        RentalStatus status = parseStatus(result.getString("status"));
        return new Rental(
                requiredInt(result,"rental_id"),
                requiredInt(result,"item_id"),
                requiredInt(result,"renter_id"),
                requiredText(result,"start_time"),
                requiredText(result,"end_time"),
                nullableText(result,"returned_at"),
                status);
    }

    private RentalStatus parseStatus(String value) throws MappingException {
        if (value == null) {
            throw new MappingException("Rental status is NULL", "status.null");
        }
        try {
            return RentalStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new MappingException("Invalid rental status: " + value, exception, "status.invalid");
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run() throws SQLException, MappingException;
    }

    public Optional<Rental> findMatchingRental(int renterId, int itemId, String startTime) throws RepositoryException {
        String sql = """
                SELECT *
                FROM rentals
                WHERE renter_id = ?
                AND item_id = ?
                AND start_time IS ?
                LIMIT 2
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, renterId);
            statement.setInt(2, itemId);
            statement.setString(3, startTime);

            try (ResultSet result = statement.executeQuery()) {
                return readUniqueMatch(result);
            }

        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find rental", exception);
        }
    }

    private Optional<Rental> readUniqueMatch(ResultSet result) throws SQLException, RepositoryException {
        if (!result.next()) {
            return Optional.empty();
        }
        Rental rental = mapRental(result);
        if (result.next()) {
            throw new AmbiguousMatchException("Multiple matching rentals found", "import.ambiguous_rental");
        }
        return Optional.of(rental);
    }

    public void insertImportedRental(Rental rental, int renterId, int itemId) throws RepositoryException {
        String sql = """
                INSERT INTO rentals (item_id, renter_id, start_time, end_time, returned_at, status)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, itemId);
            statement.setInt(2, renterId);
            statement.setString(3, rental.startTime());
            statement.setString(4, rental.endTime());
            statement.setString(5, rental.returnedAt());
            statement.setString(6, rental.status().name().toLowerCase(Locale.ROOT));

            if (statement.executeUpdate() != 1) {
                throw new RepositoryException("Creating rental did not insert exactly one row", "sql.insert_failed");
            }

        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not create rental", exception);
        }
    }
}
