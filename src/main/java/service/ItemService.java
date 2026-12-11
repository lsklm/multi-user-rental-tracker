package service;

import domain.*;
import exceptions.*;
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

    public Item createItem(String name, String description, float costPerDay) throws BusinessException, RepositoryException, InfrastructureException {
        ItemValidator.validate(name, description, costPerDay);
        Item newItem = itemRepository.create(requireOwnerId(), name, description, costPerDay, ItemStatus.AVAILABLE);
        Logger.writeAfterSave(new LogLine(Severity.INFO, "item.listed", "item_id=" + newItem.itemId() + " owner_id=" + newItem.ownerId()));

        return newItem;
    }

    public Item getOwnedItemById(int itemId) throws BusinessException, RepositoryException {
        int ownerId = requireOwnerId();
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalActionException("Item not found: " + itemId, "item.not_found"));
        if (item.ownerId() != ownerId) {
            throw new IllegalActionException("Item does not belong to the owner: " + itemId, "item.not_owner");
        }
        return item;
    }

    public Item getRentableItemById(int itemId) throws BusinessException, RepositoryException {
        int ownerId = requireOwnerId();
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalActionException("Item not found: " + itemId, "item.not_found"));
        if (item.ownerId() == ownerId) {
            throw new IllegalActionException("You cannot rent your own item: " + itemId, "item.owner");
        }
        if (!item.status().equals(ItemStatus.AVAILABLE)) {
            throw new IllegalActionException("This item cannot be rented: " + itemId, "item.not_available");
        }
        return item;
    }

    public List<Item> getInventory() throws BusinessException, RepositoryException {
        return itemRepository.findByOwner(requireOwnerId());
    }

    public List<Item> getAvailableItems() throws BusinessException, RepositoryException {
        return itemRepository.findAvailableExcludingOwner(requireOwnerId());
    }

    public List<Item> getRentedItems() throws BusinessException, RepositoryException {
        return itemRepository.findRentedByCurrentUser(requireOwnerId());
    }

    public Item delistItem(int itemId) throws BusinessException, RepositoryException, InfrastructureException {
        Item item = getOwnedItemById(itemId);
        Item delistedItem = changeStatus(item, item.status().delist());
        Logger.writeAfterSave(new LogLine(Severity.INFO, "item.delisted", "item_id=" + item.itemId() + " owner_id=" + item.ownerId()));

        return delistedItem;
    }

    public Item relistItem(int itemId) throws BusinessException, RepositoryException, InfrastructureException {
        Item item = getOwnedItemById(itemId);
        ItemStatus status = item.status().relist();
        if (itemRepository.hasActiveRental(itemId)) {
            throw new IllegalActionException("Item must be returned before it can be relisted: " + itemId, "item.invalid_status");
        }
        Item relistedItem = changeStatus(item, status);
        Logger.writeAfterSave(new LogLine(Severity.INFO, "item.relisted", "item_id=" + item.itemId() + " owner_id=" + item.ownerId()));

        return relistedItem;
    }

    private Item changeStatus(Item item, ItemStatus status) throws RepositoryException {
        itemRepository.updateStatus(item.itemId(), item.status(), status);
        return new Item(item.itemId(), item.ownerId(), item.itemName(), item.description(),
                item.costPerDay(), item.createdAt(), status);
    }

    private int requireOwnerId() throws BusinessException, RepositoryException {
        return userService.getCurrentUser()
                .orElseThrow(() -> new IllegalActionException("Create an owner account before managing items", "owner.not_found"))
                .id();
    }
}
