package com.restaurant.pos.repository.sqlite;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.database.ConnectionManager;
import com.restaurant.pos.database.DataSourceProvider;
import com.restaurant.pos.database.MigrationRunner;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.OrderLineItem;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.Payment;
import com.restaurant.pos.model.PaymentMethod;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteOrderRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void findByDateRangeSupportsNullableBoundsAndBatchLoadsLineItems() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteOrderRepository orderRepo = new SqliteOrderRepository(cm);

            User cashier = userRepo.insert(User.builder()
                    .username("cashier1")
                    .displayName("Cashier One")
                    .passwordHash("hash")
                    .role(Role.CASHIER)
                    .build());

            Instant t1 = Instant.parse("2026-12-07T08:00:00Z");
            Instant t2 = Instant.parse("2026-12-07T10:00:00Z");

            orderRepo.placeOrder(sampleOrder(cashier.id(), "Burger", 2, t1), samplePayment(t1));
            orderRepo.placeOrder(sampleOrder(cashier.id(), "Pasta", 3, t2), samplePayment(t2));

            List<Order> all = orderRepo.findByDateRange(null, null);
            assertEquals(2, all.size());
            assertEquals(3, all.get(0).lineItems().getFirst().quantity());
            assertEquals(2, all.get(1).lineItems().getFirst().quantity());

            assertEquals(1, orderRepo.findByDateRange(t2, null).size());
            assertEquals(1, orderRepo.findByDateRange(null, t2).size());
        }
    }

    @Test
    void paymentReferenceNumberPersistsAndRoundTripsViaSqlitePaymentRepository() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteOrderRepository orderRepo = new SqliteOrderRepository(cm);
            SqlitePaymentRepository paymentRepo = new SqlitePaymentRepository(cm);

            User cashier = userRepo.insert(User.builder()
                    .username("cashier1")
                    .displayName("Cashier One")
                    .passwordHash("hash")
                    .role(Role.CASHIER)
                    .build());

            Instant paidAt = Instant.parse("2026-12-07T09:15:30Z");
            Payment cardPayment = Payment.builder()
                    .method(PaymentMethod.CREDIT_CARD)
                    .amountTendered(Money.of(100))
                    .changeGiven(Money.ZERO)
                    .referenceNumber("MOCK-TXN-ABC12345")
                    .paidAt(paidAt)
                    .build();

            CheckoutResult cardResult = orderRepo.placeOrder(sampleOrder(cashier.id(), "Burger", 2, paidAt), cardPayment);
            Payment reloadedCard = paymentRepo.findByOrderId(cardResult.order().id()).orElseThrow();

            assertEquals(PaymentMethod.CREDIT_CARD, reloadedCard.method());
            assertEquals(Money.of(100), reloadedCard.amountTendered());
            assertEquals(Money.ZERO, reloadedCard.changeGiven());
            assertEquals("MOCK-TXN-ABC12345", reloadedCard.referenceNumber());
            assertEquals(paidAt, reloadedCard.paidAt());

            CheckoutResult cashResult = orderRepo.placeOrder(sampleOrder(cashier.id(), "Pasta", 1, paidAt), samplePayment(paidAt));
            Payment reloadedCash = paymentRepo.findByOrderId(cashResult.order().id()).orElseThrow();
            assertNull(reloadedCash.referenceNumber());
        }
    }

    @Test
    void findByCashierAndDateRangeFiltersByCashierProperly() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteOrderRepository orderRepo = new SqliteOrderRepository(cm);

            User cashier1 = userRepo.insert(User.builder()
                    .username("cashier1")
                    .displayName("Cashier One")
                    .passwordHash("hash")
                    .role(Role.CASHIER)
                    .build());
            User cashier2 = userRepo.insert(User.builder()
                    .username("cashier2")
                    .displayName("Cashier Two")
                    .passwordHash("hash")
                    .role(Role.CASHIER)
                    .build());

            Instant t1 = Instant.parse("2026-12-07T08:00:00Z");
            Instant t2 = Instant.parse("2026-12-07T10:00:00Z");

            orderRepo.placeOrder(sampleOrder(cashier1.id(), "Burger", 1, t1), samplePayment(t1));
            orderRepo.placeOrder(sampleOrder(cashier1.id(), "Soda", 2, t2), samplePayment(t2));
            orderRepo.placeOrder(sampleOrder(cashier2.id(), "Pasta", 1, t1), samplePayment(t1));

            List<Order> cashier1Orders = orderRepo.findByCashierAndDateRange(cashier1.id(), null, null);
            assertEquals(2, cashier1Orders.size());
            assertTrue(cashier1Orders.stream().allMatch(o -> o.cashierId().equals(cashier1.id())));

            List<Order> cashier2Orders = orderRepo.findByCashierAndDateRange(cashier2.id(), null, null);
            assertEquals(1, cashier2Orders.size());
            assertEquals(cashier2.id(), cashier2Orders.getFirst().cashierId());

            List<Order> cashier1AfterT2 = orderRepo.findByCashierAndDateRange(cashier1.id(), t2, null);
            assertEquals(1, cashier1AfterT2.size());
            assertEquals("Soda", cashier1AfterT2.getFirst().lineItems().getFirst().itemName());
        }
    }

    @Test
    void markVoidedPersistsStatusReasonVoidedByAndVoidedAt() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteOrderRepository orderRepo = new SqliteOrderRepository(cm);

            User admin = userRepo.insert(User.builder()
                    .username("admin")
                    .displayName("Admin")
                    .passwordHash("hash")
                    .role(Role.ADMINISTRATOR)
                    .build());
            User cashier = userRepo.insert(User.builder()
                    .username("cashier1")
                    .displayName("Cashier One")
                    .passwordHash("hash")
                    .role(Role.CASHIER)
                    .build());

            Instant placedAt = Instant.parse("2026-12-07T08:00:00Z");
            Instant voidedAt = Instant.parse("2026-12-07T08:30:00Z");

            CheckoutResult placed = orderRepo.placeOrder(sampleOrder(cashier.id(), "Burger", 2, placedAt), samplePayment(placedAt));
            long orderId = placed.order().id();

            orderRepo.markVoided(orderId, admin.id(), "Customer cancelled order", voidedAt);

            Order reloaded = orderRepo.findById(orderId).orElseThrow();
            assertEquals(OrderStatus.VOIDED, reloaded.status());
            assertEquals("Customer cancelled order", reloaded.voidReason());
            assertEquals(admin.id(), reloaded.voidedByUserId());
            assertEquals(voidedAt, reloaded.voidedAt());
            assertEquals(1, orderRepo.findByStatusAndDateRange(OrderStatus.VOIDED, null, null).size());
            assertTrue(orderRepo.findByStatusAndDateRange(OrderStatus.PAID, null, null).isEmpty());
        }
    }

    private static Order sampleOrder(long cashierId, String itemName, int qty, Instant placedAt) {
        return Order.builder()
                .cashierId(cashierId)
                .cashierName("Cashier One")
                .orderType(OrderType.DINE_IN)
                .lineItems(List.of(OrderLineItem.builder()
                        .itemName(itemName)
                        .unitPrice(Money.of(50))
                        .quantity(qty)
                        .build()))
                .subtotal(Money.of(50L * qty))
                .discountAmount(Money.ZERO)
                .vatRatePercent(new BigDecimal("12.00"))
                .vatAmount(Money.ZERO)
                .totalDue(Money.of(50L * qty))
                .status(OrderStatus.PAID)
                .placedAt(placedAt)
                .build();
    }

    private static Payment samplePayment(Instant paidAt) {
        return Payment.builder()
                .method(PaymentMethod.CASH)
                .amountTendered(Money.of(500))
                .changeGiven(Money.ZERO)
                .paidAt(paidAt)
                .build();
    }
}
