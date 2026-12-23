package repository;

import domain.Item;
import domain.ItemStatus;
import domain.User;
import exceptions.AmbiguousMatchException;
import exceptions.MappingException;
import exceptions.NotFoundException;
import exceptions.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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

    public List<Item> findAvailableExcludingOwner(int ownerId) throws RepositoryException {
        String sql = """
                SELECT item_id, owner_id, item_name, description, cost_per_day, created_at, status
                FROM listed_items
                WHERE owner_id != ? AND status = 'available'
                ORDER BY item_id
                """;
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
            throw SqlExceptionTranslator.translateSqlException("Could not find rentable items", exception);
        }
    }

    public List<Item> findByOwner(int ownerId) throws RepositoryException {
        return findByOwnerMatching(ownerId, "1 = 1");
    }

    public List<Item> findRentedByCurrentUser(int ownerId) throws RepositoryException {
        return findByOwnerExcluded(ownerId, """
                EXISTS (SELECT 1 FROM rentals
                        WHERE rentals.item_id = listed_items.item_id AND LOWER(rentals.status) = 'active')
                """);
    }

    private List<Item> findByOwnerExcluded(int ownerId, String predicate) throws RepositoryException {
        String sql = """
                SELECT item_id, owner_id, item_name, description, cost_per_day, created_at, status
                FROM listed_items
                WHERE owner_id != ? AND (%s)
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
            throw SqlExceptionTranslator.translateSqlException("Could not find items rented by current user and status", exception);
        }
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
                RETURNING item_id
                """;
        int id;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId);
            statement.setString(2, name);
            statement.setString(3, description);
            statement.setFloat(4, costPerDay);
            statement.setString(5, status.name().toLowerCase(Locale.ROOT));

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RepositoryException("Creating item did not return an id", "item.no_id");
                }
                id = requiredInt(result, "item_id");

            }
            return findById(id)
                    .orElseThrow(() -> new NotFoundException("Created item was not found: " + id, "item.create_record_missing"));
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
                requiredNonNegativeFloat(result, "cost_per_day"),
                requiredText(result,"created_at"),
                status);
    }

    private ItemStatus parseStatus(String value) throws MappingException {
        if (value == null) {
            throw new MappingException("Item status is NULL", "status.null");
        }
        try {
            return ItemStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new MappingException("Invalid item status: " + value, exception, "status.invalid");
        }
    }

    public Optional<Item> findMatchingItem(int ownerId, String itemName, String createdAt) throws RepositoryException {
        String sql = """
                SELECT *
                FROM listed_items
                WHERE owner_id = ?
                AND item_name = ?
                AND created_at IS ?
                LIMIT 2
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId);
            statement.setString(2, itemName);
            statement.setString(3, createdAt);

            try (ResultSet result = statement.executeQuery()) {
                return readUniqueMatch(result);
            }

        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find item", exception);
        }
    }

    private Optional<Item> readUniqueMatch(ResultSet result) throws SQLException, RepositoryException {
        if (!result.next()) {
            return Optional.empty();
        }
        Item item = mapItem(result);
        if (result.next()) {
            throw new AmbiguousMatchException("Multiple matching items found", "import.ambiguous_item");
        }
        return Optional.of(item);
    }

    public int insertImportedItem(Item item, int ownerId) throws RepositoryException {
        String sql = """
                INSERT INTO listed_items (owner_id, item_name, description, cost_per_day, created_at, status)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING item_id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId);
            statement.setString(2, item.itemName());
            statement.setString(3, item.description());
            statement.setFloat(4, item.costPerDay());
            statement.setString(5, item.createdAt());
            statement.setString(6, item.status().name().toLowerCase(Locale.ROOT));

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RepositoryException("Creating item returned no ID", "sql.no_id");
                }
                return requiredInt(result,"item_id");
            }

        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not create item", exception);
        }
    }
}
