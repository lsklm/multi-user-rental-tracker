package service;

import domain.*;
import exceptions.BusinessException;
import exceptions.IllegalActionException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import infrastructure.Logger;
import repository.ItemRepository;
import repository.RentalRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

public class RentalService {
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ItemRepository itemRepository;
    private final RentalRepository rentalRepository;
    private final UserService userService;
    private final Clock clock;

    public RentalService(
            ItemRepository itemRepository,
            RentalRepository rentalRepository,
            UserService userService) {
        this(itemRepository, rentalRepository, userService, Clock.systemDefaultZone());
    }

    public RentalService(
            ItemRepository itemRepository,
            RentalRepository rentalRepository,
            UserService userService,
            Clock clock) {
        this.itemRepository = Objects.requireNonNull(itemRepository);
        this.rentalRepository = Objects.requireNonNull(rentalRepository);
        this.userService = Objects.requireNonNull(userService);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<Item> getAvailableItems() throws IllegalActionException, RepositoryException {
        return itemRepository.findAvailableByOwner(requireOwner().id());
    }

    public List<Rental> getActiveRentals() throws IllegalActionException, RepositoryException {
        return rentalRepository.findActiveByOwner(requireOwner().id());
    }

    public Rental getRentalById(int rentalId) throws BusinessException, RepositoryException {
        User owner = requireOwner();
        Rental rental = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new IllegalActionException("Rental not found: " + rentalId, "rental.not_found"));
        requireOwnedItem(rental.itemId(), owner.id());
        return rental;
    }

    public Rental recordRental(int itemId, String renterUsername, int durationDays) throws BusinessException, RepositoryException, InfrastructureException {
        if (itemId <= 0) {
            throw new IllegalArgumentException("Item id must be positive");
        }
        if (renterUsername == null || renterUsername.isBlank()) {
            throw new IllegalArgumentException("Renter username must not be blank");
        }
        if (durationDays <= 0) {
            throw new IllegalArgumentException("Rental duration must be positive");
        }

        User owner = requireOwner();
        Item item = requireOwnedItem(itemId, owner.id());
        ItemStatus nextItemStatus = item.status().startRent();
        User renter = userService.getOrCreateUser(renterUsername);

        LocalDateTime start = LocalDateTime.now(clock).withSecond(0).withNano(0);
        Rental rental = new Rental(
                0,
                item.itemId(),
                renter.id(),
                TIMESTAMP_FORMAT.format(start),
                TIMESTAMP_FORMAT.format(start.plusDays(durationDays)),
                null,
                RentalStatus.ACTIVE);
        Rental newRental = rentalRepository.createAndRentItem(rental, nextItemStatus);
        Logger.writeLog(new LogLine(Severity.INFO, "rental.created", "rental_id=" + newRental.rentalId() + " renter_id=" + newRental.renterId() + " item_id=" + newRental.itemId()));
        return newRental;
    }

    public void confirmReturn(int rentalId) throws BusinessException, RepositoryException, InfrastructureException {
        User owner = requireOwner();
        Rental rental = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new IllegalActionException("Rental not found: " + rentalId, "rental.not_found"));
        if (rental.status() != RentalStatus.ACTIVE) {
            throw new IllegalActionException("Rental is already closed: " + rentalId, "rental.already_closed");
        }

        Item item = requireOwnedItem(rental.itemId(), owner.id());
        ItemStatus nextItemStatus = item.status().endRent();
        String returnedAt = TIMESTAMP_FORMAT.format(LocalDateTime.now(clock).withSecond(0).withNano(0));
        rentalRepository.closeRentalAndReturnItem(rental, returnedAt, nextItemStatus);
        Logger.writeLog(new LogLine(Severity.INFO, "return.confirmed", "rental_id=" + rental.rentalId() + " renter_id=" + rental.renterId() + " item_id=" + rental.itemId() + " owner_id=" + owner.id()));
    }

    private User requireOwner() throws IllegalActionException, RepositoryException {
        return userService.getOwner()
                .orElseThrow(() -> new IllegalActionException("Create an owner account before managing rentals", "owner.account_missing"));
    }

    private Item requireOwnedItem(int itemId, int ownerId) throws IllegalActionException, RepositoryException {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalActionException("Item not found: " + itemId, "item.not_found"));
        if (item.ownerId() != ownerId) {
            throw new IllegalActionException("Item does not belong to the owner: " + itemId, "item.not_owner");
        }
        return item;
    }
}
