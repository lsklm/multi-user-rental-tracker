package service;

import domain.User;
import exceptions.RepositoryException;
import exceptions.UserNotFoundException;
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

    public User createOwner(String username) throws RepositoryException {
        validateUsername(username);
        if (userRepository.findOwner().isPresent()) {
            throw new IllegalStateException("Owner already exists");
        }
        return userRepository.create(username);
    }

    public User getOrCreateUser(String username) throws RepositoryException {
        validateUsername(username);

        Optional<User> existing = userRepository.findByUsername(username);

        if (existing.isPresent()) {
            return existing.get();
        }
        return userRepository.create(username);
    }

    public User getUserById(int userId) throws UserNotFoundException, RepositoryException {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("User with an id " + userId + " was not found."));
    }

    private void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
    }
}
