package com.restaurant.pos.ui.format;

import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.Role;

public final class DisplayLabels {

    private DisplayLabels() {
    }

    public static String role(Role role) {
        return switch (role) {
            case ADMINISTRATOR -> "Administrator";
            case CASHIER -> "Cashier";
        };
    }

    public static String orderStatus(OrderStatus status) {
        return switch (status) {
            case OPEN -> "Open";
            case PAID -> "Paid";
            case VOIDED -> "Voided";
        };
    }

    public static String availability(boolean available) {
        return available ? "Available" : "Unavailable";
    }

    public static String orderType(OrderType type) {
        return switch (type) {
            case DINE_IN -> "Dine-in";
            case TAKE_OUT -> "Takeout";
        };
    }
}
