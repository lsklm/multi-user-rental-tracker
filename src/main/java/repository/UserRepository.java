package repository;

import domain.User;
import exceptions.MappingException;
import exceptions.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import static util.VerifyMapping.requiredInt;
import static util.VerifyMapping.requiredText;

public class UserRepository {
    private final Connection connection;

    public UserRepository(Connection connection) {
        this.connection = connection;
    }

    public Optional<User> findById(int id) throws RepositoryException {
        String sql = "SELECT id, username FROM users WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find user by id", exception);
        }
    }

    public Optional<User> findByUsername(String username) throws RepositoryException {
        String sql = "SELECT id, username FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find user by username", exception);
        }
    }

    public Optional<User> findOwner() throws RepositoryException {
        String sql = "SELECT id, username FROM users ORDER BY id LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find owner", exception);
        }
    }

    public User create(String username) throws RepositoryException {
        String sql = "INSERT INTO users (username) VALUES (?) RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RepositoryException("Creating user returned no row", "sql.no_row");
                }
                return new User(requiredInt(result, "id"), username);
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not create user", exception);
        }
    }

    private User mapUser(ResultSet result) throws SQLException, MappingException {
        return new User(requiredInt(result, "id"), requiredText(result,"username"));
    }
}
