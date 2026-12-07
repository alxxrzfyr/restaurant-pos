package com.restaurant.pos.util;

import com.restaurant.pos.model.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoneyFormatterTest {

    private record ExpectedFormat(Money amount, String expectedPlain, String expectedFormatted) {
    }

    @Test
    void formatAndFormatPlainProduceExpectedPhilippinePesoAndPlainStrings() {
        assertEquals("0.00", MoneyFormatter.formatPlain(Money.ZERO));
        assertEquals("\u20B1 0.00", MoneyFormatter.format(Money.ZERO));

        Money medium = Money.of(new BigDecimal("1234.50"));
        assertEquals("1,234.50", MoneyFormatter.formatPlain(medium));
        assertEquals("\u20B1 1,234.50", MoneyFormatter.format(medium));

        Money large = Money.of(new BigDecimal("1234567.89"));
        assertEquals("1,234,567.89", MoneyFormatter.formatPlain(large));
        assertEquals("\u20B1 1,234,567.89", MoneyFormatter.format(large));

        Money negative = Money.of(new BigDecimal("-50.25"));
        assertEquals("-50.25", MoneyFormatter.formatPlain(negative));
        assertEquals("\u20B1 -50.25", MoneyFormatter.format(negative));
    }

    @Test
    void formattingIsThreadSafeAcrossConcurrentThreads() throws Exception {
        List<ExpectedFormat> vectors = List.of(
                new ExpectedFormat(Money.ZERO, "0.00", "\u20B1 0.00"),
                new ExpectedFormat(Money.of(new BigDecimal("45.50")), "45.50", "\u20B1 45.50"),
                new ExpectedFormat(Money.of(new BigDecimal("1234.56")), "1,234.56", "\u20B1 1,234.56"),
                new ExpectedFormat(Money.of(new BigDecimal("9876543.21")), "9,876,543.21", "\u20B1 9,876,543.21"),
                new ExpectedFormat(Money.of(new BigDecimal("-100.05")), "-100.05", "\u20B1 -100.05")
        );

        int threadCount = 8;
        int iterationsPerThread = 200;
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>(threadCount);

        try (ExecutorService pool = Executors.newFixedThreadPool(threadCount)) {
            for (int t = 0; t < threadCount; t++) {
                int threadIndex = t;
                futures.add(pool.submit(() -> {
                    startGate.await();
                    for (int i = 0; i < iterationsPerThread; i++) {
                        ExpectedFormat v = vectors.get((threadIndex + i) % vectors.size());
                        assertEquals(v.expectedPlain(), MoneyFormatter.formatPlain(v.amount()));
                        assertEquals(v.expectedFormatted(), MoneyFormatter.format(v.amount()));
                    }
                    return null;
                }));
            }
            startGate.countDown();
            for (Future<?> future : futures) {
                future.get(15, TimeUnit.SECONDS);
            }
            pool.shutdown();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }
    }
}
