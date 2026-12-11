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
    private final ItemService itemService;
    private final Clock clock;

    public RentalService(
            ItemRepository itemRepository,
            RentalRepository rentalRepository,
            UserService userService,
            ItemService itemService) {
        this(itemRepository, rentalRepository, userService, itemService, Clock.systemDefaultZone());
    }

    public RentalService(
            ItemRepository itemRepository,
            RentalRepository rentalRepository,
            UserService userService,
            ItemService itemService,
            Clock clock) {
        this.itemRepository = Objects.requireNonNull(itemRepository);
        this.rentalRepository = Objects.requireNonNull(rentalRepository);
        this.userService = Objects.requireNonNull(userService);
        this.itemService = Objects.requireNonNull(itemService);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<Item> getAvailableItems() throws IllegalActionException, RepositoryException {
        return itemRepository.findAvailableExcludingOwner(requireCurrentUser().id());
    }

    public List<Rental> getActiveRentals() throws IllegalActionException, RepositoryException {
        return rentalRepository.findActiveByOwner(requireCurrentUser().id());
    }

    public Rental getRentalById(int rentalId) throws BusinessException, RepositoryException {
        Rental rental = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new IllegalActionException("Rental not found: " + rentalId, "rental.not_found"));
        itemService.getOwnedItemById(rental.itemId());
        return rental;
    }

    public Rental recordRental(int itemId, int durationDays) throws BusinessException, RepositoryException, InfrastructureException {
        RentalValidator.validate(itemId, durationDays);

        User renter = requireCurrentUser();
        Item item = itemService.getRentableItemById(itemId);
        ItemStatus nextItemStatus = item.status().startRent();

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
        Logger.writeAfterSave(new LogLine(Severity.INFO, "rental.created", "rental_id=" + newRental.rentalId() + " renter_id=" + newRental.renterId() + " item_id=" + newRental.itemId()));
        return newRental;
    }

    public void confirmReturn(int rentalId) throws BusinessException, RepositoryException {
        Rental rental = rentalRepository.findById(rentalId)
                .orElseThrow(() -> new IllegalActionException("Rental not found: " + rentalId, "rental.not_found"));
        if (rental.status() != RentalStatus.ACTIVE) {
            throw new IllegalActionException("Rental is already closed: " + rentalId, "rental.already_closed");
        }

        Item item = itemService.getOwnedItemById(rental.itemId());
        ItemStatus nextItemStatus = item.status().endRent();
        String returnedAt = TIMESTAMP_FORMAT.format(LocalDateTime.now(clock).withSecond(0).withNano(0));
        rentalRepository.closeRentalAndReturnItem(rental, returnedAt, nextItemStatus);
        Logger.writeAfterSave(new LogLine(Severity.INFO, "return.confirmed", "rental_id=" + rental.rentalId() + " renter_id=" + rental.renterId() + " item_id=" + rental.itemId() + " owner_id=" + item.ownerId()));
    }

    private User requireCurrentUser() throws IllegalActionException, RepositoryException {
        return userService.getCurrentUser()
                .orElseThrow(() -> new IllegalActionException("Create an owner account before managing rentals", "owner.account_missing"));
    }
}
