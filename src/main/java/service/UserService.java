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
    private User currentUser;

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
        currentUser = null;
        UserValidator.validateCredentials(username, password);
        Optional<User> user = userRepository.findByUsername(username);
        if (user.isEmpty() || !passwordHasher.verify(password, user.get().password())) {
            throw new BusinessException("Invalid username or password");
        }
        currentUser = user.get();
        return currentUser;
    }

    public Optional<User> getOwner() throws RepositoryException {
        return Optional.ofNullable(currentUser);
    }

    public void logout() {
        currentUser = null;
    }

    public User getRegisteredUser(String username) throws BusinessException, RepositoryException {
        UserValidator.validateUsername(username);
        Optional<User> user = userRepository.findByUsername(username);
        if (user.isEmpty() || user.get().password() == null || user.get().password().isBlank()) {
            throw new BusinessException("Renter must have a registered account");
        }
        return user.get();
    }

    public User getUserById(int userId) throws UserNotFoundException, RepositoryException {
        return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("User with an id " + userId + " was not found."));
    }
}
