package service;

import domain.LogLine;
import domain.Severity;
import domain.User;
import exceptions.BusinessException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
import infrastructure.Logger;
import repository.UserRepository;

import java.util.Objects;
import java.util.Optional;

public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository);
    }

    public Optional<User> getOwner() throws RepositoryException {
        return userRepository.findOwner();
    }

    public User createOwner(String username) throws RepositoryException, InfrastructureException {
        validateUsername(username);
        if (userRepository.findOwner().isPresent()) {
            throw new IllegalStateException("Owner already exists");
        }
        User owner = userRepository.create(username);
        Logger.writeLog(new LogLine(Severity.INFO, "owner.created", "owner_id=" + owner.id()));
        return owner;
    }

    public User getOrCreateUser(String username) throws RepositoryException, InfrastructureException {
        validateUsername(username);

        Optional<User> existing = userRepository.findByUsername(username);

        if (existing.isPresent()) {
            return existing.get();
        }
        User user = userRepository.create(username);
        Logger.writeLog(new LogLine(Severity.INFO, "user.created", "user_id=" + user.id()));

        return user;
    }

    public User getUserById(int userId) throws UserNotFoundException, RepositoryException {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("User with an id " + userId + " was not found.", "user.not_found"));
    }

    private void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
    }
}
