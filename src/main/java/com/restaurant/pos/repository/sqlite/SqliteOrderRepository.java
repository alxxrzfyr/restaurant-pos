package com.restaurant.pos.repository.sqlite;

import com.restaurant.pos.database.ConnectionManager;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.OrderLineItem;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.Payment;
import com.restaurant.pos.repository.OrderRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

public final class SqliteOrderRepository implements OrderRepository {

    private static final String SELECT_ORDER_WITH_CASHIER =
            "SELECT o.*, u.display_name AS cashier_name FROM orders o JOIN users u ON o.cashier_id = u.id";
    private static final int LINE_ITEM_BATCH_SIZE = 500;

    private final ConnectionManager connectionManager;

    public SqliteOrderRepository(ConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    @Override
    public Optional<Order> findById(long id) {
        return connectionManager.execute(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(SELECT_ORDER_WITH_CASHIER + " WHERE o.id = ?")) {
                stmt.setLong(1, id);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(mapOrder(rs, findLineItems(connection, id)));
                }
            }
        });
    }

    @Override
    public CheckoutResult placeOrder(Order order, Payment payment) {
        if (order == null || order.lineItems().isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one line item.");
        }
        return connectionManager.inTransaction(connection -> {
            long orderId = insertOrder(connection, order);
            insertLineItems(connection, orderId, order.lineItems());
            long paymentId = insertPayment(connection, orderId, payment);

            Order savedOrder = order.toBuilder().id(orderId).build();
            Payment savedPayment = payment.toBuilder().id(paymentId).orderId(orderId).build();
            return new CheckoutResult(savedOrder, savedPayment);
        });
    }

    @Override
    public void markVoided(long orderId, long voidedByUserId, String reason, Instant voidedAt) {
        connectionManager.execute(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "UPDATE orders SET status = ?, voided_at_epoch_ms = ?, voided_by_user_id = ?, void_reason = ? "
                            + "WHERE id = ? AND status = 'PAID'")) {
                stmt.setString(1, OrderStatus.VOIDED.name());
                stmt.setLong(2, voidedAt.toEpochMilli());
                stmt.setLong(3, voidedByUserId);
                stmt.setString(4, reason);
                stmt.setLong(5, orderId);
                int updated = stmt.executeUpdate();
                if (updated == 0) {
                    throw new IllegalStateException("Order cannot be voided");
                }
                return updated;
            }
        });
    }

    @Override
    public List<Order> findByDateRange(Instant from, Instant to) {
        return queryOrdersWithFilters(null, null, from, to);
    }

    @Override
    public List<Order> findByCashierAndDateRange(long cashierId, Instant from, Instant to) {
        return queryOrdersWithFilters(cashierId, null, from, to);
    }

    @Override
    public List<Order> findByStatusAndDateRange(OrderStatus status, Instant from, Instant to) {
        return queryOrdersWithFilters(null, status, from, to);
    }

    private List<Order> queryOrdersWithFilters(Long cashierId, OrderStatus status, Instant from, Instant to) {
        StringBuilder sql = new StringBuilder(SELECT_ORDER_WITH_CASHIER);
        StringJoiner where = new StringJoiner(" AND ", " WHERE ", "");
        where.setEmptyValue("");
        List<Object> params = new ArrayList<>(4);

        if (cashierId != null) {
            where.add("o.cashier_id = ?");
            params.add(cashierId);
        }
        if (status != null) {
            where.add("o.status = ?");
            params.add(status.name());
        }
        if (from != null) {
            where.add("o.placed_at_epoch_ms >= ?");
            params.add(from.toEpochMilli());
        }
        if (to != null) {
            where.add("o.placed_at_epoch_ms < ?");
            params.add(to.toEpochMilli());
        }
        sql.append(where).append(" ORDER BY o.placed_at_epoch_ms DESC");

        return connectionManager.execute(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    Object p = params.get(i);
                    if (p instanceof Long l) {
                        stmt.setLong(i + 1, l);
                    } else {
                        stmt.setString(i + 1, p.toString());
                    }
                }
                return mapOrderList(connection, stmt);
            }
        });
    }

    private List<Order> mapOrderList(Connection connection, PreparedStatement stmt) throws SQLException {
        List<Order> headerOnly = new ArrayList<>();
        List<Long> orderIds = new ArrayList<>();
        try (ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                long orderId = rs.getLong("id");
                orderIds.add(orderId);
                headerOnly.add(mapOrder(rs, List.of()));
            }
        }
        if (headerOnly.isEmpty()) {
            return headerOnly;
        }
        Map<Long, List<OrderLineItem>> linesByOrder = findLineItemsByOrderIds(connection, orderIds);
        List<Order> orders = new ArrayList<>(headerOnly.size());
        for (Order header : headerOnly) {
            List<OrderLineItem> lines = linesByOrder.getOrDefault(header.id(), List.of());
            orders.add(header.toBuilder().lineItems(lines).build());
        }
        return orders;
    }

    private Map<Long, List<OrderLineItem>> findLineItemsByOrderIds(Connection connection, List<Long> orderIds)
            throws SQLException {
        Map<Long, List<OrderLineItem>> byOrder = new LinkedHashMap<>();
        for (int start = 0; start < orderIds.size(); start += LINE_ITEM_BATCH_SIZE) {
            List<Long> chunk = orderIds.subList(start, Math.min(orderIds.size(), start + LINE_ITEM_BATCH_SIZE));
            String placeholders = String.join(",", java.util.Collections.nCopies(chunk.size(), "?"));
            String sql = "SELECT * FROM order_line_items WHERE order_id IN (" + placeholders + ") ORDER BY id";
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                for (int i = 0; i < chunk.size(); i++) {
                    stmt.setLong(i + 1, chunk.get(i));
                }
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        long orderId = rs.getLong("order_id");
                        byOrder.computeIfAbsent(orderId, k -> new ArrayList<>()).add(mapLineItem(rs));
                    }
                }
            }
        }
        return byOrder;
    }

    private long insertOrder(Connection connection, Order order) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO orders (cashier_id, order_type, table_number, notes, subtotal_minor, "
                        + "discount_minor, vat_rate_percent, vat_minor, total_due_minor, status, placed_at_epoch_ms) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, order.cashierId());
            stmt.setString(2, order.orderType().name());
            JdbcUtil.setNullableString(stmt, 3, order.tableNumber());
            JdbcUtil.setNullableString(stmt, 4, order.notes());
            stmt.setLong(5, order.subtotal().toMinorUnits());
            stmt.setLong(6, order.discountAmount().toMinorUnits());
            stmt.setString(7, order.vatRatePercent().toPlainString());
            stmt.setLong(8, order.vatAmount().toMinorUnits());
            stmt.setLong(9, order.totalDue().toMinorUnits());
            stmt.setString(10, order.status().name());
            stmt.setLong(11, order.placedAt().toEpochMilli());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private void insertLineItems(Connection connection, long orderId, List<OrderLineItem> lineItems) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO order_line_items (order_id, menu_item_id, item_name, unit_price_minor, quantity) "
                        + "VALUES (?, ?, ?, ?, ?)")) {
            for (OrderLineItem line : lineItems) {
                stmt.setLong(1, orderId);
                JdbcUtil.setNullableLong(stmt, 2, line.menuItemId());
                stmt.setString(3, line.itemName());
                stmt.setLong(4, line.unitPrice().toMinorUnits());
                stmt.setInt(5, line.quantity());
                stmt.addBatch();
            }
            stmt.executeBatch();
        }
    }

    private long insertPayment(Connection connection, long orderId, Payment payment) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO payments (order_id, method, amount_tendered_minor, change_given_minor, "
                        + "paid_at_epoch_ms, reference_number) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, orderId);
            stmt.setString(2, payment.method().name());
            stmt.setLong(3, payment.amountTendered().toMinorUnits());
            stmt.setLong(4, payment.changeGiven().toMinorUnits());
            stmt.setLong(5, payment.paidAt().toEpochMilli());
            JdbcUtil.setNullableString(stmt, 6, payment.referenceNumber());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private List<OrderLineItem> findLineItems(Connection connection, long orderId) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT * FROM order_line_items WHERE order_id = ? ORDER BY id")) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                List<OrderLineItem> lines = new ArrayList<>();
                while (rs.next()) {
                    lines.add(mapLineItem(rs));
                }
                return lines;
            }
        }
    }

    private static OrderLineItem mapLineItem(ResultSet rs) throws SQLException {
        return OrderLineItem.builder()
                .id(rs.getLong("id"))
                .menuItemId(JdbcUtil.getNullableLong(rs, "menu_item_id"))
                .itemName(rs.getString("item_name"))
                .unitPrice(Money.ofMinorUnits(rs.getLong("unit_price_minor")))
                .quantity(rs.getInt("quantity"))
                .build();
    }

    private static Order mapOrder(ResultSet rs, List<OrderLineItem> lineItems) throws SQLException {
        return Order.builder()
                .id(rs.getLong("id"))
                .cashierId(rs.getLong("cashier_id"))
                .cashierName(rs.getString("cashier_name"))
                .orderType(OrderType.valueOf(rs.getString("order_type")))
                .tableNumber(rs.getString("table_number"))
                .notes(rs.getString("notes"))
                .lineItems(lineItems)
                .subtotal(Money.ofMinorUnits(rs.getLong("subtotal_minor")))
                .discountAmount(Money.ofMinorUnits(rs.getLong("discount_minor")))
                .vatRatePercent(new BigDecimal(rs.getString("vat_rate_percent")))
                .vatAmount(Money.ofMinorUnits(rs.getLong("vat_minor")))
                .totalDue(Money.ofMinorUnits(rs.getLong("total_due_minor")))
                .status(OrderStatus.valueOf(rs.getString("status")))
                .placedAt(Instant.ofEpochMilli(rs.getLong("placed_at_epoch_ms")))
                .voidedAt(JdbcUtil.getNullableInstant(rs, "voided_at_epoch_ms"))
                .voidedByUserId(JdbcUtil.getNullableLong(rs, "voided_by_user_id"))
                .voidReason(rs.getString("void_reason"))
                .build();
    }
}
