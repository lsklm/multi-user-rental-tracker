package repository;

import domain.Item;
import domain.ItemStatus;
import exceptions.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class ItemRepository {
    private final Connection connection;

    public ItemRepository(Connection connection) {
        this.connection = connection;
    }

    public Optional<Item> findById(int itemId) {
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
        } catch (SQLException | IllegalArgumentException exception) {
            throw repositoryException("Could not find item by id", exception);
        }
    }

    public List<Item> findAvailableByOwner(int ownerId) {
        String sql = """
                SELECT item_id, owner_id, item_name, description, cost_per_day, created_at, status
                FROM listed_items
                WHERE owner_id = ? AND LOWER(status) = 'available'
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
        } catch (SQLException | IllegalArgumentException exception) {
            throw repositoryException("Could not find available items", exception);
        }
    }

    private Item mapItem(ResultSet result) throws SQLException {
        ItemStatus status = parseStatus(result.getString("status"));
        return new Item(
                result.getInt("item_id"),
                result.getInt("owner_id"),
                result.getString("item_name"),
                result.getString("description"),
                result.getFloat("cost_per_day"),
                result.getString("created_at"),
                status);
    }

    private ItemStatus parseStatus(String value) throws SQLException {
        if (value == null) {
            throw new SQLException("Item status is NULL");
        }
        try {
            return ItemStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new SQLException("Invalid item status: " + value, exception);
        }
    }

    private RepositoryException repositoryException(String operation, Exception cause) {
        return new RepositoryException(operation + ": " + cause.getMessage());
    }
}
