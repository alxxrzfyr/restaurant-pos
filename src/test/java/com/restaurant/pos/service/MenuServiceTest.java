package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.exception.UnauthorizedException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.testutil.InMemoryAuditEventRepository;
import com.restaurant.pos.testutil.InMemoryCategoryRepository;
import com.restaurant.pos.testutil.InMemoryMenuItemRepository;
import com.restaurant.pos.testutil.InMemoryUserRepository;
import com.restaurant.pos.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuServiceTest {

    private InMemoryMenuItemRepository menuRepo;
    private MenuService menuService;
    private User admin;
    private User cashier;

    @BeforeEach
    void setUp() {
        menuRepo = new InMemoryMenuItemRepository();
        InMemoryCategoryRepository categoryRepo = new InMemoryCategoryRepository();
        categoryRepo.insert(Category.builder().name("Meals").displayOrder(1).build());
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        admin = userRepo.insert(User.builder()
                .username("admin")
                .displayName("Admin")
                .passwordHash("hash")
                .role(Role.ADMINISTRATOR)
                .build());
        cashier = userRepo.insert(User.builder()
                .username("cashier")
                .displayName("Cashier")
                .passwordHash("hash")
                .role(Role.CASHIER)
                .build());
        AuditService auditService = new AuditService(new InMemoryAuditEventRepository());
        AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
        menuService = new MenuService(menuRepo, categoryRepo, authService, auditService);
    }

    @Test
    void setAvailabilityRequiresAdminRole() {
        MenuItem item = menuService.create(
                MenuItem.builder().name("Burger").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username());

        assertThrows(UnauthorizedException.class,
                () -> menuService.setAvailability(item.id(), false, cashier.id(), cashier.username()));
        assertTrue(menuRepo.findById(item.id()).orElseThrow().available());

        menuService.setAvailability(item.id(), false, admin.id(), admin.username());
        assertFalse(menuRepo.findById(item.id()).orElseThrow().available());
    }

    @Test
    void createAndUpdateRejectInvalidNames() {
        MenuItem existing = menuService.create(
                MenuItem.builder().name("Burger").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username());

        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("12345").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("---").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username()));

        assertThrows(ValidationException.class, () -> menuService.update(
                existing.toBuilder().name("12345").build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.update(
                existing.toBuilder().name("---").build(),
                admin.id(), admin.username()));
    }

    @Test
    void createAndUpdateRejectCaseInsensitiveDuplicateName() {
        MenuItem burger = menuService.create(
                MenuItem.builder().name("Burger").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username());
        MenuItem fries = menuService.create(
                MenuItem.builder().name("Fries").price(Money.of(new BigDecimal("20.00"))).categoryId(1L).build(),
                admin.id(), admin.username());

        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("burger").price(Money.of(new BigDecimal("35.00"))).categoryId(1L).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.update(
                fries.toBuilder().name("burger").build(),
                admin.id(), admin.username()));

        menuService.update(burger.toBuilder().price(Money.of(new BigDecimal("32.00"))).build(),
                admin.id(), admin.username());
        assertEquals(Money.of(new BigDecimal("32.00")), menuRepo.findById(burger.id()).orElseThrow().price());
    }

    @Test
    void createAndUpdateRejectInvalidPrices() {
        MenuItem existing = menuService.create(
                MenuItem.builder().name("Burger").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username());
        Money aboveMax = Money.of(Validator.MAX_MONEY.add(new BigDecimal("0.01")));

        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("Free Item").price(Money.ZERO).categoryId(1L).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("Negative Item").price(Money.of(new BigDecimal("-1.00"))).categoryId(1L).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("Too Expensive").price(aboveMax).categoryId(1L).build(),
                admin.id(), admin.username()));

        assertThrows(ValidationException.class, () -> menuService.update(
                existing.toBuilder().price(Money.ZERO).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.update(
                existing.toBuilder().price(Money.of(new BigDecimal("-5.00"))).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.update(
                existing.toBuilder().price(aboveMax).build(),
                admin.id(), admin.username()));
    }

    @Test
    void createAndUpdateRejectNonExistentCategoryId() {
        MenuItem existing = menuService.create(
                MenuItem.builder().name("Burger").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build(),
                admin.id(), admin.username());

        assertThrows(ValidationException.class, () -> menuService.create(
                MenuItem.builder().name("Pasta").price(Money.of(new BigDecimal("50.00"))).categoryId(999L).build(),
                admin.id(), admin.username()));
        assertThrows(ValidationException.class, () -> menuService.update(
                existing.toBuilder().categoryId(999L).build(),
                admin.id(), admin.username()));
    }

    @Test
    void updateAndSetAvailabilityRejectNonExistentMenuItemId() {
        MenuItem missing = MenuItem.builder()
                .id(999L)
                .name("Ghost Burger")
                .price(Money.of(new BigDecimal("30.00")))
                .categoryId(1L)
                .build();

        assertThrows(ValidationException.class, () -> menuService.update(missing, admin.id(), admin.username()));
        assertThrows(ValidationException.class,
                () -> menuService.setAvailability(999L, false, admin.id(), admin.username()));
    }
}
