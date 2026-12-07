package com.restaurant.pos.security;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LoginRateLimiter {

    private static final int PRUNE_THRESHOLD = 512;

    private final int maxAttemptsPerWindow;
    private final Duration windowDuration;
    private final Map<String, Deque<Instant>> attemptHistory = new ConcurrentHashMap<>();

    public LoginRateLimiter(int maxAttemptsPerWindow, Duration windowDuration) {
        if (maxAttemptsPerWindow <= 0) {
            throw new IllegalArgumentException("maxAttemptsPerWindow must be greater than zero");
        }
        if (windowDuration == null || windowDuration.isNegative() || windowDuration.isZero()) {
            throw new IllegalArgumentException("windowDuration must be positive");
        }
        this.maxAttemptsPerWindow = maxAttemptsPerWindow;
        this.windowDuration = windowDuration;
    }

    public static LoginRateLimiter createDefault() {
        return new LoginRateLimiter(10, Duration.ofMinutes(1));
    }

    public boolean tryAcquire(String key) {
        String normalizedKey = normalizeKey(key);
        Instant now = Instant.now();
        Instant cutoff = now.minus(windowDuration);

        if (attemptHistory.size() > PRUNE_THRESHOLD) {
            pruneStaleEntries(cutoff);
        }

        boolean[] allowed = {false};
        attemptHistory.compute(normalizedKey, (k, existing) -> {
            Deque<Instant> timestamps = existing != null ? existing : new ArrayDeque<>();
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() < maxAttemptsPerWindow) {
                timestamps.addLast(now);
                allowed[0] = true;
            }
            return timestamps;
        });
        return allowed[0];
    }

    public void reset(String key) {
        attemptHistory.remove(normalizeKey(key));
    }

    private void pruneStaleEntries(Instant cutoff) {
        for (String key : attemptHistory.keySet()) {
            attemptHistory.computeIfPresent(key, (k, timestamps) -> {
                while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                    timestamps.pollFirst();
                }
                return timestamps.isEmpty() ? null : timestamps;
            });
        }
    }

    private static String normalizeKey(String key) {
        return (key == null || key.isBlank()) ? "unknown" : key.trim().toLowerCase(Locale.ROOT);
    }
}
