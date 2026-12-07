package com.restaurant.pos.model;

import com.restaurant.pos.exception.ValidationException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Cart {

    public static final int MAX_LINE_QUANTITY = 999;

    private final Map<Long, CartLine> lines = new LinkedHashMap<>();
    private OrderType orderType;
    private String tableNumber;
    private String notes;
    private Money discount = Money.ZERO;

    public void addItem(MenuItem item) {
        adjustQuantity(item, 1);
    }

    public void removeOneUnit(MenuItem item) {
        adjustQuantity(item, -1);
    }

    public void setQuantity(MenuItem item, int quantity) {
        requireValidItem(item);
        int currentQuantity = quantityOf(item);
        if (quantity <= 0) {
            lines.remove(item.id());
            clampDiscountToSubtotal();
            return;
        }
        if (quantity > currentQuantity && !item.available()) {
            throw new ValidationException(item.name() + " is currently unavailable.");
        }
        if (quantity > MAX_LINE_QUANTITY) {
            throw new ValidationException("Quantity cannot exceed " + MAX_LINE_QUANTITY + ".");
        }
        lines.put(item.id(), new CartLine(item, quantity));
        if (quantity < currentQuantity) {
            clampDiscountToSubtotal();
        }
    }

    public void removeLine(MenuItem item) {
        requireValidItem(item);
        lines.remove(item.id());
        clampDiscountToSubtotal();
    }

    private void adjustQuantity(MenuItem item, int delta) {
        requireValidItem(item);
        int currentQuantity = quantityOf(item);
        setQuantity(item, Math.addExact(currentQuantity, delta));
    }

    public int quantityOf(MenuItem item) {
        requireValidItem(item);
        CartLine line = lines.get(item.id());
        return line == null ? 0 : line.quantity();
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public int lineCount() {
        return lines.size();
    }

    public List<CartLine> lines() {
        return new ArrayList<>(lines.values());
    }

    public Money subtotal() {
        Money total = Money.ZERO;
        for (CartLine line : lines.values()) {
            total = total.add(line.lineTotal());
        }
        return total;
    }

    public Money discount() {
        return discount;
    }

    public void setDiscount(Money discount) {
        if (discount == null || discount.isNegative()) {
            throw new IllegalArgumentException("Discount cannot be null or negative.");
        }
        if (!isEmpty() && discount.isGreaterThan(subtotal())) {
            throw new ValidationException("Discount cannot exceed subtotal.");
        }
        this.discount = discount;
    }

    public OrderType orderType() {
        return orderType;
    }

    public void setOrderType(OrderType orderType) {
        this.orderType = orderType;
    }

    public String tableNumber() {
        return tableNumber;
    }

    public void setTableNumber(String tableNumber) {
        this.tableNumber = tableNumber;
    }

    public String notes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public void clear() {
        lines.clear();
        orderType = null;
        tableNumber = null;
        notes = null;
        discount = Money.ZERO;
    }

    private void clampDiscountToSubtotal() {
        Money currentSubtotal = subtotal();
        if (discount.isGreaterThan(currentSubtotal)) {
            discount = currentSubtotal;
        }
    }

    private static void requireValidItem(MenuItem item) {
        if (item == null || item.id() == null) {
            throw new ValidationException("Menu item and ID are required.");
        }
    }
}
