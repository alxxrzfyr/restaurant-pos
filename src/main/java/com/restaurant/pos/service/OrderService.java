package com.restaurant.pos.service;

import com.restaurant.pos.exception.EmptyOrderException;
import com.restaurant.pos.exception.InsufficientPaymentException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.Cart;
import com.restaurant.pos.model.CartLine;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.OrderLineItem;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.Payment;
import com.restaurant.pos.model.PaymentMethod;
import com.restaurant.pos.repository.MenuItemRepository;
import com.restaurant.pos.repository.OrderRepository;
import com.restaurant.pos.repository.PaymentRepository;
import com.restaurant.pos.validation.Validator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class OrderService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final MenuItemRepository menuItemRepository;
    private final SettingsService settingsService;
    private final PaymentProcessor paymentProcessor;
    private final AuthService authService;
    private final AuditService auditService;

    public OrderService(OrderRepository orderRepository, PaymentRepository paymentRepository,
                        MenuItemRepository menuItemRepository, SettingsService settingsService,
                        PaymentProcessor paymentProcessor, AuthService authService, AuditService auditService) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.menuItemRepository = menuItemRepository;
        this.settingsService = settingsService;
        this.paymentProcessor = paymentProcessor;
        this.authService = authService;
        this.auditService = auditService;
    }

    public OrderTotals calculateTotals(Cart cart) {
        Objects.requireNonNull(cart, "cart");
        return calculateTotals(cart.subtotal(), cart.discount());
    }

    private OrderTotals calculateTotals(Money subtotal, Money discount) {
        if (discount.isGreaterThan(subtotal)) {
            throw new ValidationException("Discount cannot exceed subtotal");
        }
        Money taxableAmount = subtotal.subtract(discount);
        BigDecimal vatRate = settingsService.currentVatRatePercent();
        Money vat = taxableAmount.percentageOf(vatRate);
        Money totalDue = taxableAmount.add(vat);
        return new OrderTotals(subtotal, discount, vatRate, vat, totalDue);
    }

    public Money calculateChange(Money totalDue, Money amountTendered) {
        if (amountTendered.compareTo(totalDue) < 0) {
            throw new InsufficientPaymentException(totalDue, amountTendered);
        }
        return amountTendered.subtract(totalDue);
    }

    public CheckoutResult checkout(Cart cart, long cashierId, String cashierName,
                                    PaymentMethod paymentMethod, Money amountTendered) {
        Objects.requireNonNull(cart, "cart");
        Objects.requireNonNull(paymentMethod, "paymentMethod");
        if (cart.isEmpty()) {
            throw new EmptyOrderException();
        }
        if (cart.orderType() == null) {
            throw new ValidationException("Order type is required.");
        }

        String normalizedTableNumber = cart.orderType() == OrderType.TAKE_OUT
                ? null
                : Validator.requireOptionalTableNumber(cart.tableNumber());
        String notesTrimmed = Validator.requireOptionalText(cart.notes(), "Order notes", 200);
        String normalizedNotes = notesTrimmed.isEmpty() ? null : notesTrimmed;

        List<OrderLineItem> lineItems = verifyAndResolveMenuItems(cart);
        Money authoritativeSubtotal = Money.ZERO;
        for (OrderLineItem item : lineItems) {
            authoritativeSubtotal = authoritativeSubtotal.add(item.lineTotal());
        }
        OrderTotals totals = calculateTotals(authoritativeSubtotal, cart.discount());

        Money effectiveTendered;
        Money change;
        String transactionId = null;
        if (paymentMethod == PaymentMethod.CASH) {
            if (amountTendered == null) {
                throw new ValidationException("Amount tendered is required.");
            }
            Validator.requireValidMoney(amountTendered, "Amount tendered", true);
            change = calculateChange(totals.totalDue(), amountTendered);
            effectiveTendered = amountTendered;
        } else {
            transactionId = paymentProcessor.processPayment(paymentMethod, totals.totalDue());
            if (transactionId == null || transactionId.isBlank()) {
                throw new IllegalStateException("Payment processor did not return a transaction reference.");
            }
            effectiveTendered = totals.totalDue();
            change = Money.ZERO;
        }

        Instant now = Instant.now();

        Order order = Order.builder()
                .cashierId(cashierId)
                .cashierName(cashierName)
                .orderType(cart.orderType())
                .tableNumber(normalizedTableNumber)
                .notes(normalizedNotes)
                .lineItems(lineItems)
                .subtotal(totals.subtotal())
                .discountAmount(totals.discount())
                .vatRatePercent(totals.vatRatePercent())
                .vatAmount(totals.vat())
                .totalDue(totals.totalDue())
                .status(OrderStatus.PAID)
                .placedAt(now)
                .build();

        Payment payment = Payment.builder()
                .method(paymentMethod)
                .amountTendered(effectiveTendered)
                .changeGiven(change)
                .referenceNumber(transactionId)
                .paidAt(now)
                .build();

        CheckoutResult result = orderRepository.placeOrder(order, payment);
        auditService.record(AuditEventType.ORDER_PLACED, cashierId, cashierName,
                "order " + result.order().orderNumber() + " total " + totals.totalDue());
        return result;
    }

    private List<OrderLineItem> verifyAndResolveMenuItems(Cart cart) {
        List<OrderLineItem> resolved = new ArrayList<>(cart.lines().size());
        for (CartLine line : cart.lines()) {
            Long itemId = line.menuItem().id();
            if (itemId == null) {
                throw new IllegalStateException("Menu item ID is required.");
            }
            MenuItem dbItem = menuItemRepository.findById(itemId)
                    .orElseThrow(() -> new IllegalStateException(line.menuItem().name() + " no longer exists."));
            if (!dbItem.available()) {
                throw new IllegalStateException(dbItem.name() + " is currently unavailable.");
            }
            resolved.add(OrderLineItem.builder()
                    .menuItemId(dbItem.id())
                    .itemName(dbItem.name())
                    .unitPrice(dbItem.price())
                    .quantity(line.quantity())
                    .build());
        }
        return resolved;
    }

    public void voidOrder(long orderId, long voidedByUserId, String voidedByUsername, String reason) {
        authService.requireAdmin(voidedByUserId);
        String validReason;
        try {
            validReason = Validator.requireValidReason(reason, "Void reason");
        } catch (ValidationException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
        Order existing = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        if (existing.status() != OrderStatus.PAID) {
            throw new IllegalStateException("Order #" + existing.orderNumber() + " cannot be voided.");
        }
        orderRepository.markVoided(orderId, voidedByUserId, validReason, Instant.now());
        auditService.record(AuditEventType.ORDER_VOIDED, voidedByUserId, voidedByUsername,
                "order id=" + orderId + " reason=" + validReason);
    }

    public List<Order> findOrderHistory(Instant from, Instant to) {
        return orderRepository.findByDateRange(from, to);
    }

    public List<Order> findOrderHistoryForCashier(long cashierId, Instant from, Instant to) {
        return orderRepository.findByCashierAndDateRange(cashierId, from, to);
    }

    public Optional<Order> findOrderById(long orderId) {
        return orderRepository.findById(orderId);
    }

    public Optional<Payment> findPaymentForOrder(long orderId) {
        return paymentRepository.findByOrderId(orderId);
    }
}
