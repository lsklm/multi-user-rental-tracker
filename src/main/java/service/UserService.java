package service;

import domain.User;
import exceptions.UserNotFoundException;
import repository.UserRepository;

import java.util.Objects;
import java.util.Optional;

public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository);
    }

    public Optional<User> getOwner() {
        return userRepository.findOwner();
    }

    public User createOwner(String username) {
        validateUsername(username);
        if (userRepository.findOwner().isPresent()) {
            throw new IllegalStateException("Owner already exists");
        }
        return userRepository.create(username);
    }

    public User getOrCreateUser(String username) {
        validateUsername(username);
        return userRepository.findByUsername(username)
                .orElseGet(() -> userRepository.create(username));
    }

    public User getUserById(int userId) throws UserNotFoundException {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("User with an id " + userId + " was not found."));
    }

    private void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
    }
}
