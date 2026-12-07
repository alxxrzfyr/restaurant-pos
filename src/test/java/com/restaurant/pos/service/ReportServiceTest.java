package com.restaurant.pos.service;

import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.OrderLineItem;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.Payment;
import com.restaurant.pos.model.PaymentMethod;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.testutil.InMemoryOrderRepository;
import com.restaurant.pos.testutil.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportServiceTest {

    private InMemoryOrderRepository orderRepository;
    private InMemoryUserRepository userRepository;
    private ReportService reportService;

    private User cashier1;
    private User cashier2;

    @BeforeEach
    void setUp() {
        orderRepository = new InMemoryOrderRepository();
        userRepository = new InMemoryUserRepository();
        reportService = new ReportService(orderRepository, userRepository);

        cashier1 = userRepository.insert(User.builder()
                .username("alice")
                .displayName("Alice Santos")
                .passwordHash("hash")
                .role(Role.CASHIER)
                .build());
        cashier2 = userRepository.insert(User.builder()
                .username("bob")
                .displayName("Bob Reyes")
                .passwordHash("hash")
                .role(Role.CASHIER)
                .build());
    }

    @Test
    void salesReportCashierBreakdownWithUnknownFallbackAndVoidReport() {
        Instant from = Instant.parse("2026-12-07T00:00:00Z");
        Instant to = Instant.parse("2026-12-08T00:00:00Z");

        placeOrder(cashier1.id(), "Alice Santos", OrderStatus.PAID, from.plusSeconds(3600), List.of(
                line("Burger", 30, 3),
                line("Soda", 25, 1)
        ));
        placeOrder(cashier2.id(), "Bob Reyes", OrderStatus.PAID, from.plusSeconds(7200), List.of(
                line("Burger", 30, 2),
                line("Pasta", 95, 6)
        ));
        placeOrder(999L, "Deleted Cashier", OrderStatus.PAID, from.plusSeconds(10800), List.of(
                line("Soda", 25, 3)
        ));

        Order voided = placeOrder(cashier1.id(), "Alice Santos", OrderStatus.VOIDED, from.plusSeconds(14400), List.of(
                line("Steak", 250, 10)
        ));

        placeOrder(cashier1.id(), "Alice Santos", OrderStatus.PAID, from.minusSeconds(1), List.of(
                line("Burger", 30, 50)
        ));
        placeOrder(cashier1.id(), "Alice Santos", OrderStatus.VOIDED, to, List.of(
                line("Steak", 250, 5)
        ));

        SalesReport report = reportService.salesReport(from, to);
        assertEquals(3, report.orderCount());
        assertEquals(15, report.itemsSold());
        assertEquals(Money.of(new BigDecimal("918.40")), report.grossRevenue());
        assertEquals(Money.of(new BigDecimal("98.40")), report.vatCollected());
        assertEquals(Money.of(new BigDecimal("820.00")), report.netRevenue());

        assertEquals(3, report.topSellingItems().size());
        assertEquals(new TopSellingItem("Pasta", 6, Money.of(570)), report.topSellingItems().get(0));
        assertEquals(new TopSellingItem("Burger", 5, Money.of(150)), report.topSellingItems().get(1));
        assertEquals(new TopSellingItem("Soda", 4, Money.of(100)), report.topSellingItems().get(2));

        Map<String, CashierSalesReport> byCashier = reportService.salesByCashier(from, to).stream()
                .collect(Collectors.toMap(CashierSalesReport::cashierName, r -> r));
        assertEquals(3, byCashier.size());
        assertEquals(new CashierSalesReport("Alice Santos", 1, Money.of(new BigDecimal("128.80"))),
                byCashier.get("Alice Santos"));
        assertEquals(new CashierSalesReport("Bob Reyes", 1, Money.of(new BigDecimal("705.60"))),
                byCashier.get("Bob Reyes"));
        assertEquals(new CashierSalesReport("Unknown", 1, Money.of(new BigDecimal("84.00"))),
                byCashier.get("Unknown"));

        List<Order> voids = reportService.voidReport(from, to);
        assertEquals(1, voids.size());
        assertEquals(voided.id(), voids.getFirst().id());

        Instant emptyFrom = Instant.parse("2026-12-10T00:00:00Z");
        Instant emptyTo = Instant.parse("2026-12-11T00:00:00Z");
        assertTrue(reportService.salesByCashier(emptyFrom, emptyTo).isEmpty());
        assertTrue(reportService.voidReport(emptyFrom, emptyTo).isEmpty());
    }

    @Test
    void salesReportLimitsTopSellingItemsToTen() {
        Instant from = Instant.parse("2026-12-07T00:00:00Z");
        Instant to = Instant.parse("2026-12-08T00:00:00Z");

        List<OrderLineItem> twelveItems = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            twelveItems.add(line("Item-" + i, 10, i));
        }
        placeOrder(cashier1.id(), "Alice Santos", OrderStatus.PAID, from.plusSeconds(60), twelveItems);

        SalesReport report = reportService.salesReport(from, to);
        assertEquals(10, report.topSellingItems().size());
        assertEquals("Item-12", report.topSellingItems().getFirst().itemName());
        assertEquals(12, report.topSellingItems().getFirst().quantitySold());
        assertEquals("Item-3", report.topSellingItems().getLast().itemName());
        assertEquals(3, report.topSellingItems().getLast().quantitySold());
    }

    private static OrderLineItem line(String name, long price, int qty) {
        return OrderLineItem.builder()
                .itemName(name)
                .unitPrice(Money.of(price))
                .quantity(qty)
                .build();
    }

    private Order placeOrder(long cashierId, String cashierName, OrderStatus status,
                             Instant placedAt, List<OrderLineItem> items) {
        Money subtotal = Money.ZERO;
        for (OrderLineItem item : items) {
            subtotal = subtotal.add(item.lineTotal());
        }
        BigDecimal vatRate = new BigDecimal("12.00");
        Money vat = subtotal.percentageOf(vatRate);
        Money totalDue = subtotal.add(vat);

        Order order = Order.builder()
                .cashierId(cashierId)
                .cashierName(cashierName)
                .orderType(OrderType.DINE_IN)
                .lineItems(items)
                .subtotal(subtotal)
                .discountAmount(Money.ZERO)
                .vatRatePercent(vatRate)
                .vatAmount(vat)
                .totalDue(totalDue)
                .status(status)
                .placedAt(placedAt)
                .build();

        Payment payment = Payment.builder()
                .method(PaymentMethod.CASH)
                .amountTendered(totalDue)
                .changeGiven(Money.ZERO)
                .paidAt(placedAt)
                .build();

        return orderRepository.placeOrder(order, payment).order();
    }
}
