package service;

import domain.User;
import domain.UserValidator;
import exceptions.BusinessException;
import exceptions.RepositoryException;
import exceptions.UniqueConstraintException;
import exceptions.UserNotFoundException;
import infrastructure.PasswordHasher;
import repository.UserRepository;

import java.util.Objects;
import java.util.Optional;

public class UserService {
    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;

    public UserService(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.passwordHasher = new PasswordHasher();
    }

    public User register(String username, String password) throws BusinessException, RepositoryException {
        UserValidator.validateCredentials(username, password);
        String passwordHash = passwordHasher.hash(password);
        try {
            return userRepository.create(username, passwordHash);
        } catch (UniqueConstraintException exception) {
            throw new BusinessException("Username is already taken");
        }
    }

    public User login(String username, String password) throws BusinessException, RepositoryException {
        UserValidator.validateCredentials(username, password);
        Optional<User> user = userRepository.findByUsername(username);
        if (user.isEmpty() || !passwordHasher.verify(password, user.get().password())) {
            throw new BusinessException("Invalid username or password");
        }
        return user.get();
    }

    public Optional<User> getOwner() throws RepositoryException {
        return userRepository.findOwner();
    }

    public User createOwner(String username) throws RepositoryException {
        UserValidator.validateUsername(username);
        if (userRepository.findOwner().isPresent()) {
            throw new IllegalStateException("Owner already exists");
        }
        return userRepository.create(username);
    }

    public User getOrCreateUser(String username) throws RepositoryException {
        UserValidator.validateUsername(username);

        Optional<User> existing = userRepository.findByUsername(username);

        if (existing.isPresent()) {
            return existing.get();
        }
        return userRepository.create(username);
    }

    public User getUserById(int userId) throws UserNotFoundException, RepositoryException {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("User with an id " + userId + " was not found."));
    }
}
