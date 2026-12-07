package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.exception.EmptyOrderException;
import com.restaurant.pos.exception.InsufficientPaymentException;
import com.restaurant.pos.exception.UnauthorizedException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Cart;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.PaymentMethod;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.testutil.InMemoryAuditEventRepository;
import com.restaurant.pos.testutil.InMemoryMenuItemRepository;
import com.restaurant.pos.testutil.InMemoryOrderRepository;
import com.restaurant.pos.testutil.InMemoryPaymentRepository;
import com.restaurant.pos.testutil.InMemorySettingsRepository;
import com.restaurant.pos.testutil.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderServiceTest {

    private InMemoryOrderRepository orderRepository;
    private InMemoryMenuItemRepository menuItemRepository;
    private OrderService orderService;

    private User admin;
    private User cashier;
    private MenuItem burger;
    private MenuItem soda;

    @BeforeEach
    void setUp() {
        orderRepository = new InMemoryOrderRepository();
        menuItemRepository = new InMemoryMenuItemRepository();
        InMemorySettingsRepository settingsRepository = new InMemorySettingsRepository();
        settingsRepository.set("business.vatRatePercent", "12.00");

        AuditService auditService = new AuditService(new InMemoryAuditEventRepository());
        InMemoryUserRepository userRepository = new InMemoryUserRepository();
        admin = userRepository.insert(User.builder()
                .username("admin")
                .displayName("Admin")
                .role(Role.ADMINISTRATOR)
                .passwordHash("hash")
                .active(true)
                .build());
        cashier = userRepository.insert(User.builder()
                .username("cashier1")
                .displayName("Cashier One")
                .role(Role.CASHIER)
                .passwordHash("hash")
                .active(true)
                .build());
        AppConfig config = new AppConfig();
        AuthService authService = new AuthService(userRepository, auditService, config, null);
        SettingsService settingsService = new SettingsService(settingsRepository, authService, auditService);
        orderService = new OrderService(
                orderRepository,
                new InMemoryPaymentRepository(),
                menuItemRepository,
                settingsService,
                new MockPaymentProcessor(),
                authService,
                auditService);

        burger = menuItemRepository.insert(
                MenuItem.builder().name("Burger").price(Money.of(new BigDecimal("30.00"))).categoryId(1L).build());
        soda = menuItemRepository.insert(
                MenuItem.builder().name("Soda").price(Money.of(new BigDecimal("25.00"))).categoryId(2L).build());
    }

    private Cart cartWithBurgerAndSoda() {
        Cart cart = new Cart();
        cart.addItem(burger);
        cart.addItem(soda);
        cart.addItem(soda);
        cart.setOrderType(OrderType.DINE_IN);
        return cart;
    }

    @Test
    void calculateTotalsAppliesVatOnTopOfSubtotal() {
        Cart cart = cartWithBurgerAndSoda();
        OrderTotals totals = orderService.calculateTotals(cart);

        assertEquals(Money.of(new BigDecimal("80.00")), totals.subtotal());
        assertEquals(Money.of(new BigDecimal("9.60")), totals.vat());
        assertEquals(Money.of(new BigDecimal("89.60")), totals.totalDue());
    }

    @Test
    void calculateTotalsAppliesDiscountBeforeVat() {
        Cart cart = cartWithBurgerAndSoda();
        cart.setDiscount(Money.of(new BigDecimal("10.00")));

        OrderTotals totals = orderService.calculateTotals(cart);

        assertEquals(Money.of(new BigDecimal("8.40")), totals.vat());
        assertEquals(Money.of(new BigDecimal("78.40")), totals.totalDue());
    }

    @Test
    void calculateChangeReturnsDifferenceWhenTenderedCoversTotal() {
        Money change = orderService.calculateChange(Money.of(new BigDecimal("89.60")), Money.of(new BigDecimal("100.00")));
        assertEquals(Money.of(new BigDecimal("10.40")), change);
    }

    @Test
    void calculateChangeThrowsWhenTenderedIsInsufficient() {
        InsufficientPaymentException ex = assertThrows(InsufficientPaymentException.class,
                () -> orderService.calculateChange(Money.of(new BigDecimal("89.60")), Money.of(new BigDecimal("50.00"))));
        assertEquals(Money.of(new BigDecimal("89.60")), ex.amountDue());
    }

    @Test
    void checkoutRejectsEmptyCart() {
        assertThrows(EmptyOrderException.class, () -> orderService.checkout(
                new Cart(), 1L, "cashier1", PaymentMethod.CASH, Money.of(new BigDecimal("100.00"))));
    }

    @Test
    void checkoutPersistsOrderWithGeneratedOrderNumber() {
        Cart cart = cartWithBurgerAndSoda();
        CheckoutResult result = orderService.checkout(cart, 7L, "cashier1", PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));

        assertEquals("0001", result.order().orderNumber());
        assertEquals(Money.of(new BigDecimal("10.40")), result.change());
        assertEquals(2, result.order().lineItems().size());
    }

    @Test
    void checkoutGeneratesSequentialOrderNumbersAcrossOrders() {
        orderService.checkout(cartWithBurgerAndSoda(), 7L, "cashier1", PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));
        CheckoutResult second = orderService.checkout(cartWithBurgerAndSoda(), 7L, "cashier1", PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));

        assertEquals("0002", second.order().orderNumber());
    }

    @Test
    void checkoutWithExactAmountGivesZeroChange() {
        Cart cart = cartWithBurgerAndSoda();
        OrderTotals totals = orderService.calculateTotals(cart);
        CheckoutResult result = orderService.checkout(cart, 7L, "cashier1", PaymentMethod.CASH, totals.totalDue());

        assertTrue(result.change().isZero());
    }

    @Test
    void discountExceedingSubtotalThrowsValidationAndItemReductionClampsDiscount() {
        Cart cart = cartWithBurgerAndSoda();
        assertThrows(ValidationException.class, () -> cart.setDiscount(Money.of(new BigDecimal("80.01"))));

        Cart emptyCartWithDiscount = new Cart();
        emptyCartWithDiscount.setDiscount(Money.of(new BigDecimal("10.00")));
        assertThrows(ValidationException.class, () -> orderService.calculateTotals(emptyCartWithDiscount));

        cart.setDiscount(Money.of(new BigDecimal("60.00")));
        cart.removeOneUnit(soda);
        assertEquals(Money.of(new BigDecimal("55.00")), cart.subtotal());
        assertEquals(Money.of(new BigDecimal("55.00")), cart.discount());

        cart.removeLine(soda);
        assertEquals(Money.of(new BigDecimal("30.00")), cart.subtotal());
        assertEquals(Money.of(new BigDecimal("30.00")), cart.discount());

        cart.setQuantity(burger, 0);
        assertEquals(Money.ZERO, cart.subtotal());
        assertEquals(Money.ZERO, cart.discount());
    }

    @Test
    void voidOrderRejectsBlankReasonAndPreventsDoubleVoid() {
        CheckoutResult result = orderService.checkout(
                cartWithBurgerAndSoda(), 7L, "cashier1", PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));
        long orderId = result.order().id();

        assertThrows(IllegalArgumentException.class, () -> orderService.voidOrder(orderId, 1L, "admin", "   "));

        orderService.voidOrder(orderId, 1L, "admin", "Customer changed mind");
        assertEquals(OrderStatus.VOIDED, orderService.findOrderById(orderId).orElseThrow().status());

        assertThrows(IllegalStateException.class,
                () -> orderService.voidOrder(orderId, admin.id(), admin.username(), "Duplicate void"));
    }

    @Test
    void cardCheckoutChargesExactTotalSetsZeroChangeAndPopulatesReferenceNumber() {
        for (PaymentMethod method : new PaymentMethod[]{PaymentMethod.DEBIT_CARD, PaymentMethod.CREDIT_CARD}) {
            Cart cart = cartWithBurgerAndSoda();
            OrderTotals totals = orderService.calculateTotals(cart);
            Money overTendered = totals.totalDue().add(Money.of(new BigDecimal("500.00")));

            CheckoutResult result = orderService.checkout(
                    cart, cashier.id(), cashier.username(), method, overTendered);

            assertEquals(method, result.payment().method());
            assertEquals(totals.totalDue(), result.payment().amountTendered());
            assertEquals(Money.ZERO, result.change());
            assertEquals(Money.ZERO, result.payment().changeGiven());
            assertNotNull(result.payment().referenceNumber());
            assertFalse(result.payment().referenceNumber().isBlank());
        }
    }

    @Test
    void checkoutRejectsUnavailableMenuItemInCart() {
        MenuItem alreadyUnavailable = menuItemRepository.insert(MenuItem.builder()
                .name("Sold Out Steak")
                .price(Money.of(new BigDecimal("250.00")))
                .categoryId(1L)
                .available(false)
                .build());

        Cart unavailableCart = new Cart();
        assertThrows(ValidationException.class, () -> unavailableCart.addItem(alreadyUnavailable));
        assertThrows(ValidationException.class, () -> unavailableCart.setQuantity(alreadyUnavailable, 1));

        MenuItem becomesUnavailable = menuItemRepository.insert(MenuItem.builder()
                .name("Fresh Pasta")
                .price(Money.of(new BigDecimal("180.00")))
                .categoryId(1L)
                .available(true)
                .build());

        Cart cart = new Cart();
        cart.addItem(burger);
        cart.addItem(becomesUnavailable);
        cart.setOrderType(OrderType.DINE_IN);

        menuItemRepository.setAvailability(becomesUnavailable.id(), false);

        assertThrows(IllegalStateException.class, () -> orderService.checkout(
                cart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("500.00"))));
        assertTrue(orderRepository.findByDateRange(null, null).isEmpty());
    }

    @Test
    void voidOrderRejectsNonAdminCashierWithUnauthorizedException() {
        CheckoutResult result = orderService.checkout(
                cartWithBurgerAndSoda(), cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));
        long orderId = result.order().id();

        assertThrows(UnauthorizedException.class,
                () -> orderService.voidOrder(orderId, cashier.id(), cashier.username(), "Cashier void attempt"));
        assertEquals(OrderStatus.PAID, orderService.findOrderById(orderId).orElseThrow().status());
    }

    @Test
    void cartSetDiscountRejectsNegativeMoney() {
        Cart cart = new Cart();
        assertThrows(IllegalArgumentException.class,
                () -> cart.setDiscount(Money.of(new BigDecimal("-0.01"))));
    }

    @Test
    void zeroTotalCheckoutSucceedsWithZeroTenderedAndZeroChange() {
        Cart cart = cartWithBurgerAndSoda();
        cart.setDiscount(cart.subtotal());

        OrderTotals totals = orderService.calculateTotals(cart);
        assertEquals(Money.ZERO, totals.totalDue());

        CheckoutResult result = orderService.checkout(
                cart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.ZERO);

        assertEquals(OrderStatus.PAID, result.order().status());
        assertEquals(Money.ZERO, result.order().totalDue());
        assertEquals(Money.ZERO, result.payment().amountTendered());
        assertEquals(Money.ZERO, result.change());
    }

    @Test
    void cartCapsQuantityAtMaxLineQuantityAndThrowsOnExceeding() {
        Cart cart = new Cart();
        cart.setQuantity(burger, Cart.MAX_LINE_QUANTITY);
        assertEquals(999, cart.quantityOf(burger));

        assertThrows(ValidationException.class, () -> cart.addItem(burger));
        assertThrows(ValidationException.class, () -> cart.setQuantity(burger, Cart.MAX_LINE_QUANTITY + 1));
        assertEquals(Cart.MAX_LINE_QUANTITY, cart.quantityOf(burger));
    }

    @Test
    void checkoutUsesAuthoritativeMenuItemPriceAndNameOverStaleCart() {
        Cart cart = new Cart();
        cart.addItem(burger);
        cart.setOrderType(OrderType.DINE_IN);

        menuItemRepository.update(burger.toBuilder()
                .name("Prime Burger")
                .price(Money.of(new BigDecimal("50.00")))
                .build());

        CheckoutResult result = orderService.checkout(
                cart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));

        assertEquals(Money.of(new BigDecimal("50.00")), result.order().subtotal());
        assertEquals(Money.of(new BigDecimal("6.00")), result.order().vatAmount());
        assertEquals(Money.of(new BigDecimal("56.00")), result.order().totalDue());
        assertEquals(Money.of(new BigDecimal("44.00")), result.change());
        assertEquals("Prime Burger", result.order().lineItems().get(0).itemName());
        assertEquals(Money.of(new BigDecimal("50.00")), result.order().lineItems().get(0).unitPrice());
    }

    @Test
    void checkoutClearsTableNumberOnTakeOutAndRejectsInvalidTableNumberOnDineIn() {
        Cart takeOutCart = cartWithBurgerAndSoda();
        takeOutCart.setOrderType(OrderType.TAKE_OUT);
        takeOutCart.setTableNumber("Table 5");

        CheckoutResult takeOutResult = orderService.checkout(
                takeOutCart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));
        assertNull(takeOutResult.order().tableNumber());

        Cart dineInCart = cartWithBurgerAndSoda();
        dineInCart.setOrderType(OrderType.DINE_IN);
        dineInCart.setTableNumber("-5");
        assertThrows(ValidationException.class, () -> orderService.checkout(
                dineInCart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00"))));

        dineInCart.setTableNumber("T1\n");
        assertThrows(ValidationException.class, () -> orderService.checkout(
                dineInCart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00"))));

        dineInCart.setTableNumber("Table #4-A");
        CheckoutResult dineInResult = orderService.checkout(
                dineInCart, cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));
        assertEquals("Table #4-A", dineInResult.order().tableNumber());
    }

    @Test
    void voidOrderRejectsNumbersOnlySymbolsOnlyAndTooShortReasons() {
        CheckoutResult result = orderService.checkout(
                cartWithBurgerAndSoda(), cashier.id(), cashier.username(), PaymentMethod.CASH, Money.of(new BigDecimal("100.00")));
        long orderId = result.order().id();

        assertThrows(IllegalArgumentException.class,
                () -> orderService.voidOrder(orderId, admin.id(), admin.username(), "12345"));
        assertThrows(IllegalArgumentException.class,
                () -> orderService.voidOrder(orderId, admin.id(), admin.username(), "---"));
        assertThrows(IllegalArgumentException.class,
                () -> orderService.voidOrder(orderId, admin.id(), admin.username(), "ok"));
        assertEquals(OrderStatus.PAID, orderService.findOrderById(orderId).orElseThrow().status());
    }
}
