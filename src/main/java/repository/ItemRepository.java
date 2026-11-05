package repository;

import domain.Item;
import domain.ItemStatus;
import exceptions.MappingException;
import exceptions.NotFoundException;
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

public class ItemRepository {
    private final Connection connection;

    public ItemRepository(Connection connection) {
        this.connection = connection;
    }

    public Optional<Item> findById(int itemId) throws RepositoryException {
        String sql = """
                SELECT item_id, owner_id, item_name, description, cost_per_day, created_at, status
                FROM listed_items
                WHERE item_id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, itemId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapItem(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find item by id", exception);
        }
    }

    public List<Item> findAvailableByOwner(int ownerId) throws RepositoryException {
        return findByOwnerMatching(ownerId, "LOWER(status) = 'available'");
    }

    public List<Item> findByOwner(int ownerId) throws RepositoryException {
        return findByOwnerMatching(ownerId, "1 = 1");
    }

    public List<Item> findRentedByOwner(int ownerId) throws RepositoryException {
        return findByOwnerMatching(ownerId, """
                EXISTS (SELECT 1 FROM rentals
                        WHERE rentals.item_id = listed_items.item_id AND LOWER(rentals.status) = 'active')
                """);
    }

    private List<Item> findByOwnerMatching(int ownerId, String predicate) throws RepositoryException {
        String sql = """
                SELECT item_id, owner_id, item_name, description, cost_per_day, created_at, status
                FROM listed_items
                WHERE owner_id = ? AND (%s)
                ORDER BY item_id
                """.formatted(predicate);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId);
            try (ResultSet result = statement.executeQuery()) {
                List<Item> items = new ArrayList<>();
                while (result.next()) {
                    items.add(mapItem(result));
                }
                return List.copyOf(items);
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find items by owner and status", exception);
        }
    }

    public Item create(int ownerId, String name, String description, float costPerDay, ItemStatus status) throws RepositoryException {
        String sql = """
                INSERT INTO listed_items (owner_id, item_name, description, cost_per_day, status)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, ownerId);
            statement.setString(2, name);
            statement.setString(3, description);
            statement.setFloat(4, costPerDay);
            statement.setString(5, status.name().toLowerCase(Locale.ROOT));
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Creating item did not insert exactly one row");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new RepositoryException("Creating item did not return an id");
                }
                int id = keys.getInt(1);
                if (keys.wasNull()) {
                    throw new MappingException("Generated ID is NULL");
                }

                return findById(id)
                        .orElseThrow(() -> new NotFoundException("Created item was not found: " + id));
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not create item", exception);
        }
    }

    public boolean hasActiveRental(int itemId) throws RepositoryException {
        String sql = "SELECT 1 FROM rentals WHERE item_id = ? AND LOWER(status) = 'active' LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, itemId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not check active rental", exception);
        }
    }

    public void updateStatus(int itemId, ItemStatus expectedStatus, ItemStatus newStatus) throws RepositoryException {
        String sql = """
                UPDATE listed_items SET status = ?
                WHERE item_id = ? AND LOWER(status) = ?
                  AND (? <> 'available' OR NOT EXISTS (
                      SELECT 1 FROM rentals WHERE item_id = ? AND LOWER(status) = 'active'
                  ))
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            String status = newStatus.name().toLowerCase(Locale.ROOT);
            statement.setString(1, status);
            statement.setInt(2, itemId);
            statement.setString(3, expectedStatus.name().toLowerCase(Locale.ROOT));
            statement.setString(4, status);
            statement.setInt(5, itemId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Item is missing, its status changed, or it still has an active rental");
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not update item status", exception);
        }
    }

    private Item mapItem(ResultSet result) throws SQLException, MappingException {
        ItemStatus status = parseStatus(result.getString("status"));
        return new Item(
                requiredInt(result, "item_id"),
                requiredInt(result, "owner_id"),
                requiredText(result,"item_name"),
                requiredText(result,"description"),
                requiredPositiveFloat(result, "cost_per_day"),
                requiredText(result,"created_at"),
                status);
    }

    private ItemStatus parseStatus(String value) throws MappingException {
        if (value == null) {
            throw new MappingException("Item status is NULL");
        }
        try {
            return ItemStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new MappingException("Invalid item status: " + value, exception);
        }
    }
}
