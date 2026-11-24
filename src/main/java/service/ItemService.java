package service;

import domain.Item;
import domain.ItemStatus;
import domain.LogLine;
import domain.Severity;
import exceptions.IllegalActionException;
import exceptions.InfrastructureException;
import exceptions.RepositoryException;
import infrastructure.Logger;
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

    public Item createItem(String name, String description, float costPerDay) throws IllegalActionException, RepositoryException, InfrastructureException {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name must not be blank");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Item description must not be blank");
        }
        if (!Float.isFinite(costPerDay) || costPerDay <= 0) {
            throw new IllegalArgumentException("Cost per day must be positive finite number");
        }
        Item newItem = itemRepository.create(requireOwnerId(), name, description, costPerDay, ItemStatus.AVAILABLE);
        Logger.writeLog(new LogLine(Severity.INFO, "item.listed", "item_id=" + newItem.itemId() + " owner_id=" + newItem.ownerId()));

        return newItem;
    }

    public Item getItemById(int itemId) throws IllegalActionException, RepositoryException {
        int ownerId = requireOwnerId();
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalActionException("Item not found: " + itemId, "item.not_found"));
        if (item.ownerId() != ownerId) {
            throw new IllegalActionException("Item does not belong to the owner: " + itemId, "item.not_owner");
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

    public Item delistItem(int itemId) throws IllegalActionException, RepositoryException, InfrastructureException {
        Item item = getItemById(itemId);
        Item delistedItem = changeStatus(item, item.status().delist());
        Logger.writeLog(new LogLine(Severity.INFO, "item.delisted", "item_id=" + item.itemId() + " owner_id=" + item.ownerId()));

        return delistedItem;
    }

    public Item relistItem(int itemId) throws IllegalActionException, RepositoryException, InfrastructureException {
        Item item = getItemById(itemId);
        ItemStatus status = item.status().relist();
        if (itemRepository.hasActiveRental(itemId)) {
            throw new IllegalActionException("Item must be returned before it can be relisted: " + itemId, "item.invalid_status");
        }
        Item relistedItem = changeStatus(item, status);
        Logger.writeLog(new LogLine(Severity.INFO, "item.relisted", "item_id=" + item.itemId() + " owner_id=" + item.ownerId()));

        return relistedItem;
    }

    private Item changeStatus(Item item, ItemStatus status) throws RepositoryException {
        itemRepository.updateStatus(item.itemId(), item.status(), status);
        return new Item(item.itemId(), item.ownerId(), item.itemName(), item.description(),
                item.costPerDay(), item.createdAt(), status);
    }

    private int requireOwnerId() throws IllegalActionException, RepositoryException {
        return userService.getOwner()
                .orElseThrow(() -> new IllegalActionException("Create an owner account before managing items", "owner.not_found"))
                .id();
    }
}
