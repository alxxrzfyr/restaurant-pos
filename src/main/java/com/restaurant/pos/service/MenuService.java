package com.restaurant.pos.service;

import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.repository.CategoryRepository;
import com.restaurant.pos.repository.MenuItemRepository;
import com.restaurant.pos.validation.Validator;

import java.util.List;
import java.util.Objects;

public final class MenuService {

    private final MenuItemRepository menuItemRepository;
    private final CategoryRepository categoryRepository;
    private final AuthService authService;
    private final AuditService auditService;

    public MenuService(MenuItemRepository menuItemRepository, CategoryRepository categoryRepository,
                       AuthService authService, AuditService auditService) {
        this.menuItemRepository = menuItemRepository;
        this.categoryRepository = categoryRepository;
        this.authService = authService;
        this.auditService = auditService;
    }

    public List<MenuItem> findAll() {
        return menuItemRepository.findAll();
    }

    public List<MenuItem> findAllAvailable() {
        return menuItemRepository.findAllAvailable();
    }

    public MenuItem create(MenuItem item, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        MenuItem normalized = validateAndNormalize(item, null);
        MenuItem created = menuItemRepository.insert(normalized);
        auditService.record(AuditEventType.MENU_ITEM_CREATED, actingUserId, actingUsername, created.name());
        return created;
    }

    public void update(MenuItem item, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (item == null) {
            throw new ValidationException("Menu item must not be null.");
        }
        if (item.id() == null || menuItemRepository.findById(item.id()).isEmpty()) {
            throw new ValidationException("Menu item does not exist.");
        }
        MenuItem normalized = validateAndNormalize(item, item.id());
        menuItemRepository.update(normalized);
        auditService.record(AuditEventType.MENU_ITEM_UPDATED, actingUserId, actingUsername, normalized.name());
    }

    public void setAvailability(long itemId, boolean available, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (menuItemRepository.findById(itemId).isEmpty()) {
            throw new ValidationException("Menu item does not exist.");
        }
        menuItemRepository.setAvailability(itemId, available);
        auditService.record(AuditEventType.MENU_ITEM_AVAILABILITY_CHANGED, actingUserId, actingUsername,
                "id=" + itemId + " available=" + available);
    }

    private MenuItem validateAndNormalize(MenuItem item, Long excludeItemId) {
        if (item == null) {
            throw new ValidationException("Menu item must not be null.");
        }
        String trimmedName = Validator.requireValidName(item.name(), "Item name");
        for (MenuItem existing : menuItemRepository.findAll()) {
            if ((excludeItemId == null || !Objects.equals(existing.id(), excludeItemId))
                    && existing.name().equalsIgnoreCase(trimmedName)) {
                throw new ValidationException("An item with this name already exists");
            }
        }
        Validator.requireValidMoney(item.price(), "Selling price", false);
        if (item.cost() != null) {
            Validator.requireValidMoney(item.cost(), "Cost price", true);
        }
        if (item.categoryId() == null || categoryRepository.findById(item.categoryId()).isEmpty()) {
            throw new ValidationException("Selected category does not exist");
        }
        return item.toBuilder().name(trimmedName).build();
    }
}
