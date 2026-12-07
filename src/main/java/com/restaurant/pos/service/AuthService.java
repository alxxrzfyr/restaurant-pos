package com.restaurant.pos.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.exception.AccountLockedException;
import com.restaurant.pos.exception.AuthenticationException;
import com.restaurant.pos.exception.UnauthorizedException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.repository.UserRepository;
import com.restaurant.pos.security.LoginRateLimiter;

import java.time.Duration;
import java.time.Instant;

public final class AuthService {

    private static final int BCRYPT_COST = 12;
    public static final int MAX_USERNAME_LENGTH = 50;
    public static final int MAX_PASSWORD_LENGTH = 128;
    private static final String DUMMY_HASH = BCrypt.withDefaults().hashToString(BCRYPT_COST, "dummy_constant_time_security_hash".toCharArray());

    private final UserRepository userRepository;
    private final AuditService auditService;
    private final LoginRateLimiter rateLimiter;
    private final int maxFailedAttempts;
    private final Duration lockoutWindow;
    private final Duration lockoutDuration;

    public AuthService(UserRepository userRepository, AuditService auditService, AppConfig config, LoginRateLimiter rateLimiter) {
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.rateLimiter = rateLimiter;
        this.maxFailedAttempts = config.loginMaxFailedAttempts();
        this.lockoutWindow = Duration.ofMinutes(config.loginLockoutWindowMinutes());
        this.lockoutDuration = Duration.ofMinutes(config.loginLockoutDurationMinutes());
    }

    public User login(String username, char[] password) {
        String trimmedUsername = username == null ? null : username.trim();
        String auditUsername = sanitizeForLog(trimmedUsername);

        if (trimmedUsername == null || trimmedUsername.isEmpty() || trimmedUsername.length() > MAX_USERNAME_LENGTH
                || password == null || password.length == 0 || password.length > MAX_PASSWORD_LENGTH) {
            auditService.record(AuditEventType.LOGIN_FAILURE, null, auditUsername, "invalid input size or format");
            throw new AuthenticationException("Invalid username or password.");
        }

        if (rateLimiter != null && !rateLimiter.tryAcquire(trimmedUsername)) {
            auditService.record(AuditEventType.LOGIN_FAILURE, null, auditUsername, "rate limit exceeded");
            throw new AuthenticationException("Too many login attempts. Please wait a minute before trying again.");
        }

        User user = userRepository.findByUsername(trimmedUsername).orElse(null);
        if (user == null) {
            verifyPassword(password, DUMMY_HASH);
            auditService.record(AuditEventType.LOGIN_FAILURE, null, auditUsername, "unknown username");
            throw new AuthenticationException("Invalid username or password.");
        }

        if (!user.active()) {
            verifyPassword(password, DUMMY_HASH);
            auditService.record(AuditEventType.LOGIN_FAILURE, user.id(), user.username(), "account disabled");
            throw new AuthenticationException("This account has been disabled.");
        }

        Instant now = Instant.now();
        if (user.isCurrentlyLocked(now)) {
            verifyPassword(password, DUMMY_HASH);
            auditService.record(AuditEventType.LOGIN_FAILURE, user.id(), user.username(), "account locked");
            throw new AccountLockedException("Account is locked. Try again later.", user.lockedUntil());
        }

        if (!verifyPassword(password, user.passwordHash())) {
            recordFailedAttempt(user, now);
            throw new AuthenticationException("Invalid username or password.");
        }

        clearFailedAttempts(user);
        if (rateLimiter != null) {
            rateLimiter.reset(trimmedUsername);
        }
        auditService.record(AuditEventType.LOGIN_SUCCESS, user.id(), user.username(), null);
        return user;
    }

    public void verifyCurrentUserPassword(User user, char[] password) {
        if (password == null || password.length == 0 || password.length > MAX_PASSWORD_LENGTH) {
            auditService.record(AuditEventType.LOGIN_FAILURE,
                    user != null ? user.id() : null,
                    user != null ? user.username() : null,
                    "re-authentication failed");
            throw new AuthenticationException("Incorrect password.");
        }

        if (user == null || !user.active()) {
            verifyPassword(password, DUMMY_HASH);
            auditService.record(AuditEventType.LOGIN_FAILURE,
                    user != null ? user.id() : null,
                    user != null ? user.username() : null,
                    "re-authentication failed");
            throw new AuthenticationException("Incorrect password.");
        }

        User fresh = user.id() != null
                ? userRepository.findById(user.id()).orElse(null)
                : user;
        if (fresh == null || !fresh.active()) {
            verifyPassword(password, DUMMY_HASH);
            auditService.record(AuditEventType.LOGIN_FAILURE, user.id(), user.username(), "re-authentication failed");
            throw new AuthenticationException("Incorrect password.");
        }

        if (!verifyPassword(password, fresh.passwordHash())) {
            auditService.record(AuditEventType.LOGIN_FAILURE, user.id(), user.username(), "re-authentication failed");
            throw new AuthenticationException("Incorrect password.");
        }
    }

    public void logout(User user) {
        if (user != null) {
            auditService.record(AuditEventType.LOGOUT, user.id(), user.username(), null);
        }
    }

    public String hashPassword(char[] password) {
        if (password == null || password.length == 0 || password.length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be between 1 and " + MAX_PASSWORD_LENGTH + " characters.");
        }
        return BCrypt.withDefaults().hashToString(BCRYPT_COST, password);
    }

    private boolean verifyPassword(char[] password, String hash) {
        return BCrypt.verifyer().verify(password, hash).verified;
    }

    private void recordFailedAttempt(User user, Instant now) {
        boolean withinWindow = user.lastFailedLoginAt() != null
                && now.isBefore(user.lastFailedLoginAt().plus(lockoutWindow));
        int attempts = (withinWindow ? user.failedLoginAttempts() : 0) + 1;

        User.Builder updated = user.toBuilder()
                .failedLoginAttempts(attempts)
                .lastFailedLoginAt(now);

        if (attempts >= maxFailedAttempts) {
            updated.lockedUntil(now.plus(lockoutDuration));
            userRepository.update(updated.build());
            auditService.record(AuditEventType.ACCOUNT_LOCKED, user.id(), user.username(),
                    "locked after " + attempts + " failed attempts");
        } else {
            userRepository.update(updated.build());
            auditService.record(AuditEventType.LOGIN_FAILURE, user.id(), user.username(),
                    "attempt " + attempts + " of " + maxFailedAttempts);
        }
    }

    private void clearFailedAttempts(User user) {
        if (user.failedLoginAttempts() > 0 || user.lockedUntil() != null) {
            userRepository.update(user.toBuilder()
                    .failedLoginAttempts(0)
                    .lastFailedLoginAt(null)
                    .lockedUntil(null)
                    .build());
        }
    }

    public void requireAdmin(long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User not found: " + userId));
        requireAdmin(user);
    }

    public void requireAdmin(User user) {
        if (user == null || user.role() != Role.ADMINISTRATOR || !user.active()) {
            auditService.record(AuditEventType.SECURITY_VIOLATION,
                    user != null ? user.id() : null,
                    user != null ? user.username() : null,
                    "Unauthorized admin action attempt");
            throw new UnauthorizedException("User does not have active admin privileges.");
        }
    }

    private static String sanitizeForLog(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\r", "").replace("\n", "");
    }
}
