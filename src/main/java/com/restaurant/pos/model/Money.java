package com.restaurant.pos.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.regex.Pattern;

public final class Money implements Comparable<Money> {

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal MAX_PARSE_AMOUNT = new BigDecimal("999999999.99");
    private static final Pattern PARSE_PATTERN = Pattern.compile("^-?\\d+(\\.\\d{1,2})?$");

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    private final BigDecimal amount;

    private Money(BigDecimal amount) {
        this.amount = amount.setScale(SCALE, ROUNDING);
    }

    public static Money of(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        return new Money(amount);
    }

    public static Money of(long majorUnits) {
        return new Money(BigDecimal.valueOf(majorUnits));
    }

    public static Money ofMinorUnits(long minorUnits) {
        return new Money(BigDecimal.valueOf(minorUnits, SCALE));
    }

    public static Money parse(String text) {
        if (text == null) {
            throw new NumberFormatException("Money text cannot be null.");
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty() || !PARSE_PATTERN.matcher(trimmed).matches()) {
            throw new NumberFormatException("Invalid money format: " + text);
        }
        BigDecimal parsed = new BigDecimal(trimmed);
        if (parsed.abs().compareTo(MAX_PARSE_AMOUNT) > 0) {
            throw new NumberFormatException("Money value out of range: " + text);
        }
        return new Money(parsed);
    }

    public Money add(Money other) {
        return new Money(this.amount.add(other.amount));
    }

    public Money subtract(Money other) {
        return new Money(this.amount.subtract(other.amount));
    }

    public Money multiply(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        return new Money(this.amount.multiply(BigDecimal.valueOf(quantity)));
    }

    public Money percentageOf(BigDecimal percent) {
        if (percent == null || percent.signum() < 0) {
            throw new IllegalArgumentException("percent must not be null or negative");
        }
        BigDecimal rate = percent.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
        return new Money(this.amount.multiply(rate));
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isGreaterThan(Money other) {
        Objects.requireNonNull(other, "other");
        return this.amount.compareTo(other.amount) > 0;
    }

    public BigDecimal toBigDecimal() {
        return amount;
    }

    public String toPlainString() {
        return amount.toPlainString();
    }

    public long toMinorUnits() {
        return amount.movePointRight(SCALE).longValueExact();
    }

    @Override
    public int compareTo(Money other) {
        return this.amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Money other)) {
            return false;
        }
        return this.amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return amount.hashCode();
    }

    @Override
    public String toString() {
        return toPlainString();
    }
}
