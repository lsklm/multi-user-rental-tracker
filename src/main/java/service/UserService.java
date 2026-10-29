package service;

import domain.User;
import repository.UserRepository;

import java.util.Objects;

public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository);
    }

    public User getOwnerOrCreate(String username) {
        validateUsername(username);
        return userRepository.findOwner().orElseGet(() -> userRepository.create(username));
    }

    public User getOrCreateUser(String username) {
        validateUsername(username);
        return userRepository.findByUsername(username)
                .orElseGet(() -> userRepository.create(username));
    }

    private void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
    }
}
