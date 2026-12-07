package com.restaurant.pos.service;

import com.restaurant.pos.model.AuditEvent;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.testutil.InMemoryAuditEventRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditServiceTest {

    @Test
    void verifyChainSucceedsAcrossEventsWithPipesBackslashesAndNulls() {
        InMemoryAuditEventRepository repository = new InMemoryAuditEventRepository();
        AuditService auditService = new AuditService(repository);

        auditService.record(AuditEventType.LOGIN_SUCCESS, 1L, "user|with\\slash", "details|with\\backslash\\0and|pipes");
        auditService.record(AuditEventType.LOGIN_FAILURE, null, null, null);
        auditService.record(AuditEventType.ORDER_PLACED, 2L, "cashier\\0", "order=0001|total=100.00");

        List<AuditEvent> events = repository.all();
        assertEquals(3, events.size());
        assertNull(events.get(0).prevHash());
        assertNotNull(events.get(0).hash());
        assertEquals(events.get(0).hash(), events.get(1).prevHash());
        assertEquals(events.get(1).hash(), events.get(2).prevHash());

        assertTrue(AuditService.verifyChain(events));
        assertTrue(AuditService.verifyChain(List.of()));
        assertFalse(AuditService.verifyChain(null));
        assertFalse(AuditService.verifyChain(Collections.singletonList(null)));
    }

    @Test
    void escapingPreventsDelimiterBoundaryCollisions() {
        InMemoryAuditEventRepository repoA = new InMemoryAuditEventRepository();
        InMemoryAuditEventRepository repoB = new InMemoryAuditEventRepository();
        AuditService serviceA = new AuditService(repoA);
        AuditService serviceB = new AuditService(repoB);

        serviceA.record(AuditEventType.USER_UPDATED, 1L, "alice|bob", "c");
        serviceB.record(AuditEventType.USER_UPDATED, 1L, "alice", "bob|c");

        assertTrue(AuditService.verifyChain(repoA.all()));
        assertTrue(AuditService.verifyChain(repoB.all()));
        assertNotEquals(repoA.all().getFirst().hash(), repoB.all().getFirst().hash());
    }

    @Test
    void verifyChainDetectsTamperingInAnyFieldOrChainLinkage() {
        InMemoryAuditEventRepository repository = new InMemoryAuditEventRepository();
        AuditService auditService = new AuditService(repository);

        auditService.record(AuditEventType.LOGIN_SUCCESS, 1L, "admin", "login");
        auditService.record(AuditEventType.SETTINGS_CHANGED, 1L, "admin", "vat=12.00");
        auditService.record(AuditEventType.ORDER_VOIDED, 1L, "admin", "order=0003");

        List<AuditEvent> valid = repository.all();
        assertTrue(AuditService.verifyChain(valid));

        AuditEvent target = valid.get(1);

        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .details("vat=0.00").build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .username("attacker").build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .userId(99L).build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .eventType(AuditEventType.APPLICATION_ERROR).build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .occurredAt(target.occurredAt().plusMillis(1)).build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .hash("0".repeat(64)).build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 1, copyWith(target)
                .prevHash("tampered-prev-hash").build())));
        assertFalse(AuditService.verifyChain(replaceAt(valid, 0, copyWith(valid.get(0))
                .prevHash("non-null-genesis-prev-hash").build())));

        List<AuditEvent> missingMiddle = List.of(valid.get(0), valid.get(2));
        assertFalse(AuditService.verifyChain(missingMiddle));
    }

    private static List<AuditEvent> replaceAt(List<AuditEvent> events, int index, AuditEvent replacement) {
        List<AuditEvent> copy = new ArrayList<>(events);
        copy.set(index, replacement);
        return copy;
    }

    private static AuditEvent.Builder copyWith(AuditEvent source) {
        return AuditEvent.builder()
                .id(source.id())
                .occurredAt(source.occurredAt())
                .userId(source.userId())
                .username(source.username())
                .eventType(source.eventType())
                .details(source.details())
                .hash(source.hash())
                .prevHash(source.prevHash());
    }
}
