package repository;

import domain.User;
import exceptions.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

public class UserRepository {
    private final Connection connection;

    public UserRepository(Connection connection) {
        this.connection = connection;
    }

    public Optional<User> findById(int id) {
        String sql = "SELECT id, username FROM users WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw repositoryException("Could not find user by id", exception);
        }
    }

    public Optional<User> findByUsername(String username) {
        String sql = "SELECT id, username FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw repositoryException("Could not find user by username", exception);
        }
    }

    public Optional<User> findOwner() {
        String sql = "SELECT id, username FROM users ORDER BY id LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
        } catch (SQLException exception) {
            throw repositoryException("Could not find owner", exception);
        }
    }

    public User create(String username) {
        String sql = "INSERT INTO users (username) VALUES (?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, username);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Creating user did not insert exactly one row");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Creating user did not return an id");
                }
                return new User(keys.getInt(1), username);
            }
        } catch (SQLException exception) {
            throw repositoryException("Could not create user", exception);
        }
    }

    private RepositoryException repositoryException(String operation, SQLException cause) {
        String action = operation.substring("Could not ".length());
        String message = cause.getErrorCode() == 19
                ? "Constraint violation while attempting to " + action
                : operation;
        return new RepositoryException(message + ": " + cause.getMessage());
    }

    private User mapUser(ResultSet result) throws SQLException {
        return new User(result.getInt("id"), result.getString("username"));
    }
}
