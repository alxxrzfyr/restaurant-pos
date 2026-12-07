package com.restaurant.pos.service;

import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.AuditEvent;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.repository.AuditEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public final class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    public synchronized void record(AuditEventType eventType, Long userId, String username, String details) {
        if (eventType == null) {
            throw new ValidationException("Audit event type is required.");
        }
        Instant now = Instant.now();
        String prevHash = auditEventRepository.findLatest().map(AuditEvent::hash).orElse(null);
        String dataToHash = buildPayload(prevHash, now, userId, username, eventType, details);
        String hash = computeHash(dataToHash);

        AuditEvent event = AuditEvent.builder()
                .occurredAt(now)
                .userId(userId)
                .username(username)
                .eventType(eventType)
                .details(details)
                .hash(hash)
                .prevHash(prevHash)
                .build();
        auditEventRepository.insert(event);
        log.info("{} user={} details={}", eventType, sanitizeLog(username), sanitizeLog(details));
    }

    public List<AuditEvent> findByDateRange(Instant from, Instant to) {
        if (from == null || to == null) {
            throw new ValidationException("Date range start and end are required.");
        }
        if (from.isAfter(to)) {
            throw new ValidationException("Start date cannot be after end date.");
        }
        return auditEventRepository.findByDateRange(from, to);
    }

    public static boolean verifyChain(List<AuditEvent> chronologicalEvents) {
        if (chronologicalEvents == null) {
            return false;
        }
        String expectedPrevHash = null;
        for (AuditEvent event : chronologicalEvents) {
            if (event == null) {
                return false;
            }
            if (!Objects.equals(expectedPrevHash, event.prevHash())) {
                return false;
            }
            String expectedHash = computeHash(buildPayload(
                    event.prevHash(),
                    event.occurredAt(),
                    event.userId(),
                    event.username(),
                    event.eventType(),
                    event.details()));
            if (!expectedHash.equals(event.hash())) {
                return false;
            }
            expectedPrevHash = event.hash();
        }
        return true;
    }

    private static String sanitizeLog(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\r", "").replace("\n", "");
    }

    private static String buildPayload(String prevHash, Instant occurredAt, Long userId,
                                       String username, AuditEventType eventType, String details) {
        return escape(prevHash)
                + "|" + occurredAt.toEpochMilli()
                + "|" + escape(userId != null ? Long.toString(userId) : null)
                + "|" + escape(username)
                + "|" + escape(eventType != null ? eventType.name() : null)
                + "|" + escape(details);
    }

    private static String escape(String value) {
        if (value == null) {
            return "\\0";
        }
        return value.replace("\\", "\\\\").replace("|", "\\|");
    }

    private static String computeHash(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(2 * encodedhash.length);
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed to compute hash", e);
        }
    }
}
