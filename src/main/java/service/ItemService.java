package service;

import domain.Item;
import domain.ItemStatus;
import exceptions.IllegalActionException;
import exceptions.RepositoryException;
import repository.ItemRepository;

import java.util.List;
import java.util.Objects;

public class ItemService {
    private final ItemRepository itemRepository;
    private final UserService userService;

    public ItemService(ItemRepository itemRepository, UserService userService) {
        this.itemRepository = Objects.requireNonNull(itemRepository);
        this.userService = Objects.requireNonNull(userService);
    }

    public Item createItem(String name, String description, float costPerDay) throws IllegalActionException, RepositoryException {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name must not be blank");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Item description must not be blank");
        }
        if (!Float.isFinite(costPerDay) || costPerDay <= 0) {
            throw new IllegalArgumentException("Cost per day must be positive finite number");
        }
        return itemRepository.create(requireOwnerId(), name, description, costPerDay, ItemStatus.AVAILABLE);
    }

    public Item getItemById(int itemId) throws IllegalActionException, RepositoryException {
        int ownerId = requireOwnerId();
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalActionException("Item not found: " + itemId));
        if (item.ownerId() != ownerId) {
            throw new IllegalActionException("Item does not belong to the owner: " + itemId);
        }
        return item;
    }

    public List<Item> getInventory() throws IllegalActionException, RepositoryException {
        return itemRepository.findByOwner(requireOwnerId());
    }

    public List<Item> getAvailableItems() throws IllegalActionException, RepositoryException {
        return itemRepository.findAvailableByOwner(requireOwnerId());
    }

    public List<Item> getRentedItems() throws IllegalActionException, RepositoryException {
        return itemRepository.findRentedByOwner(requireOwnerId());
    }

    public Item delistItem(int itemId) throws IllegalActionException, RepositoryException {
        Item item = getItemById(itemId);
        return changeStatus(item, item.status().delist());
    }

    public Item relistItem(int itemId) throws IllegalActionException, RepositoryException {
        Item item = getItemById(itemId);
        ItemStatus status = item.status().relist();
        if (itemRepository.hasActiveRental(itemId)) {
            throw new IllegalActionException("Item must be returned before it can be relisted: " + itemId);
        }
        return changeStatus(item, status);
    }

    private Item changeStatus(Item item, ItemStatus status) throws RepositoryException {
        itemRepository.updateStatus(item.itemId(), item.status(), status);
        return new Item(item.itemId(), item.ownerId(), item.itemName(), item.description(),
                item.costPerDay(), item.createdAt(), status);
    }

    private int requireOwnerId() throws IllegalActionException, RepositoryException {
        return userService.getOwner()
                .orElseThrow(() -> new IllegalActionException("Create an owner account before managing items"))
                .id();
    }
}
