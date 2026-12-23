package repository;

import domain.User;
import exceptions.MappingException;
import exceptions.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static util.VerifyMapping.requiredInt;
import static util.VerifyMapping.nullableText;
import static util.VerifyMapping.requiredText;

public class UserRepository {
    private final Connection connection;

    public UserRepository(Connection connection) {
        this.connection = connection;
    }

    public Optional<User> findById(int id) throws RepositoryException {
        String sql = "SELECT id, username, password, created_at FROM users WHERE id = ?";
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
        String sql = "SELECT id, username, password, created_at FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not find user by username", exception);
        }
    }

    public List<User> findAll() throws RepositoryException {
        String sql = "SELECT id, username, password, created_at FROM users ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            List<User> users = new ArrayList<>();
            while (result.next()) {
                users.add(mapUser(result));
            }
            return users;
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not list users", exception);
        }
    }

    public void setPasswordHashForLegacyUser(User user, String passwordHash) throws RepositoryException {
        String sql = "UPDATE users SET password = ? WHERE id = ? AND password IS ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, passwordHash);
            statement.setInt(2, user.id());
            statement.setString(3, user.password());
            if (statement.executeUpdate() != 1) {
                throw new RepositoryException("Could not update legacy user; the account changed", "sql.no_user");
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not update legacy user", exception);
        }
    }

    public User create(String username, String passwordHash) throws RepositoryException {
        String sql = "INSERT INTO users (username, password) VALUES (?, ?) RETURNING id, username, password, created_at";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RepositoryException("Creating user returned no row", "sql.no_row");
                }
                return mapUser(result);
            }
        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not create user", exception);
        }
    }

    private User mapUser(ResultSet result) throws SQLException, MappingException {
        return new User(requiredInt(result, "id"), requiredText(result, "username"),
                nullableText(result, "password"), requiredText(result, "created_at"));
    }

    public int insertImportedUser(User user) throws RepositoryException {
        String sql = """
                INSERT INTO users (username, password, created_at)
                VALUES (?, ?, ?)
                RETURNING id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, user.username());
            statement.setString(2, user.password());
            statement.setString(3, user.createdAt());

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new RepositoryException("Creating user returned no ID", "sql.no_id");
                }
                return requiredInt(result,"id");
            }

        } catch (SQLException exception) {
            throw SqlExceptionTranslator.translateSqlException("Could not create user", exception);
        }
    }
}
