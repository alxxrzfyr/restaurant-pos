package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.exception.CategoryInUseException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.repository.UserRepository;
import com.restaurant.pos.testutil.InMemoryAuditEventRepository;
import com.restaurant.pos.testutil.InMemoryCategoryRepository;
import com.restaurant.pos.testutil.InMemoryMenuItemRepository;
import com.restaurant.pos.testutil.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CategoryServiceTest {

    private InMemoryCategoryRepository categoryRepository;
    private InMemoryMenuItemRepository menuItemRepository;
    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryRepository = new InMemoryCategoryRepository();
        menuItemRepository = new InMemoryMenuItemRepository();
        UserRepository userRepository = new InMemoryUserRepository();
        userRepository.insert(User.builder()
                .username("admin")
                .displayName("Admin")
                .role(Role.ADMINISTRATOR)
                .passwordHash("hash")
                .active(true)
                .build());
        AuditService auditService = new AuditService(new InMemoryAuditEventRepository());
        AppConfig config = new AppConfig();
        AuthService authService = new AuthService(userRepository, auditService, config, null);
        categoryService = new CategoryService(categoryRepository, menuItemRepository, authService, auditService);
    }

    @Test
    void deleteSucceedsWhenCategoryHasNoMenuItems() {
        Category category = categoryService.create("Drinks", 1, 1L, "admin");

        categoryService.delete(category.id(), 1L, "admin");

        assertTrue(categoryRepository.findAllOrdered().isEmpty());
    }

    @Test
    void deleteRejectedWhenCategoryStillHasMenuItems() {
        Category category = categoryService.create("Drinks", 1, 1L, "admin");
        menuItemRepository.insert(MenuItem.builder()
                .name("Soda")
                .price(Money.of(new BigDecimal("25.00")))
                .categoryId(category.id())
                .build());

        assertThrows(CategoryInUseException.class, () -> categoryService.delete(category.id(), 1L, "admin"));
    }

    @Test
    void findAllOrderedReturnsCategoriesByDisplayOrder() {
        categoryService.create("Desserts", 3, 1L, "admin");
        categoryService.create("Meals", 1, 1L, "admin");
        categoryService.create("Drinks", 2, 1L, "admin");

        var ordered = categoryService.findAllOrdered();

        assertEquals("Meals", ordered.get(0).name());
        assertEquals("Drinks", ordered.get(1).name());
        assertEquals("Desserts", ordered.get(2).name());
    }

    @Test
    void createAndUpdateRejectCaseInsensitiveDuplicateNames() {
        Category drinks = categoryService.create("Drinks", 1, 1L, "admin");
        Category meals = categoryService.create("Meals", 2, 1L, "admin");

        assertThrows(IllegalArgumentException.class, () -> categoryService.create("drinks", 3, 1L, "admin"));
        assertThrows(IllegalArgumentException.class, () -> categoryService.create("  DRINKS  ", 3, 1L, "admin"));

        Category duplicateUpdate = meals.toBuilder().name("drinks").build();
        assertThrows(IllegalArgumentException.class, () -> categoryService.update(duplicateUpdate, 1L, "admin"));

        Category sameCategoryCaseChange = drinks.toBuilder().name("DRINKS").displayOrder(5).build();
        categoryService.update(sameCategoryCaseChange, 1L, "admin");
        assertEquals("DRINKS", categoryRepository.findById(drinks.id()).orElseThrow().name());
    }

    @Test
    void createAndUpdateRejectBlankNamesWithValidationException() {
        Category existing = categoryService.create("Drinks", 1, 1L, "admin");

        assertThrows(ValidationException.class, () -> categoryService.create("", 2, 1L, "admin"));
        assertThrows(ValidationException.class, () -> categoryService.create("   ", 2, 1L, "admin"));
        assertThrows(ValidationException.class, () -> categoryService.create(null, 2, 1L, "admin"));

        assertThrows(ValidationException.class,
                () -> categoryService.update(existing.toBuilder().name("   ").build(), 1L, "admin"));
        assertThrows(ValidationException.class,
                () -> categoryService.update(existing.toBuilder().name("").build(), 1L, "admin"));
    }
}
