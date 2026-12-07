package com.restaurant.pos.service;

import com.restaurant.pos.exception.CategoryInUseException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.repository.CategoryRepository;
import com.restaurant.pos.repository.MenuItemRepository;
import com.restaurant.pos.validation.Validator;

import java.util.List;
import java.util.Objects;

public final class CategoryService {

    private final CategoryRepository categoryRepository;
    private final MenuItemRepository menuItemRepository;
    private final AuthService authService;
    private final AuditService auditService;

    public CategoryService(CategoryRepository categoryRepository, MenuItemRepository menuItemRepository,
                           AuthService authService, AuditService auditService) {
        this.categoryRepository = categoryRepository;
        this.menuItemRepository = menuItemRepository;
        this.authService = authService;
        this.auditService = auditService;
    }

    public List<Category> findAllOrdered() {
        return categoryRepository.findAllOrdered();
    }

    public Category create(String name, int displayOrder, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        Validator.requireNonNegative(displayOrder, "Display order");
        String validName = validateUniqueName(name, null);
        Category category = categoryRepository.insert(Category.builder().name(validName).displayOrder(displayOrder).build());
        auditService.record(AuditEventType.CATEGORY_CREATED, actingUserId, actingUsername, category.name());
        return category;
    }

    public void update(Category category, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (category == null) {
            throw new IllegalArgumentException("Category must not be null.");
        }
        if (category.id() == null || categoryRepository.findById(category.id()).isEmpty()) {
            throw new ValidationException("Category does not exist.");
        }
        Validator.requireNonNegative(category.displayOrder(), "Display order");
        String validName = validateUniqueName(category.name(), category.id());
        Category updated = category.toBuilder().name(validName).build();
        categoryRepository.update(updated);
        auditService.record(AuditEventType.CATEGORY_UPDATED, actingUserId, actingUsername, updated.name());
    }

    private String validateUniqueName(String name, Long excludeCategoryId) {
        String trimmed = Validator.requireValidName(name, "Category name");
        for (Category existing : categoryRepository.findAllOrdered()) {
            if ((excludeCategoryId == null || !Objects.equals(existing.id(), excludeCategoryId))
                    && existing.name().equalsIgnoreCase(trimmed)) {
                throw new IllegalArgumentException("A category named '" + trimmed + "' already exists.");
            }
        }
        return trimmed;
    }

    public void delete(long categoryId, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (categoryRepository.findById(categoryId).isEmpty()) {
            throw new ValidationException("Category does not exist.");
        }
        List<MenuItem> itemsInCategory = menuItemRepository.findByCategory(categoryId);
        if (!itemsInCategory.isEmpty()) {
            throw new CategoryInUseException(itemsInCategory.size());
        }
        categoryRepository.delete(categoryId);
        auditService.record(AuditEventType.CATEGORY_DELETED, actingUserId, actingUsername, "id=" + categoryId);
    }
}
