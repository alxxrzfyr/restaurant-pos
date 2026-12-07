package com.restaurant.pos.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.restaurant.pos.exception.DuplicateUsernameException;
import com.restaurant.pos.exception.UnauthorizedException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.repository.UserRepository;
import com.restaurant.pos.validation.Validator;

import java.util.List;

public final class UserService {

    private final UserRepository userRepository;
    private final AuthService authService;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, AuthService authService, AuditService auditService) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.auditService = auditService;
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    public User create(String username, String displayName, char[] password, Role role,
                        long actingUserId, String actingUsername) {
        return create(username, displayName, password, role, null, actingUserId, actingUsername);
    }

    public User create(String username, String displayName, char[] password, Role role, String photoPath,
                        long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        String validUsername = Validator.requireValidUsername(username);
        String validDisplayName = Validator.requireValidName(displayName, "Staff name");
        if (role == null) {
            throw new ValidationException("Role cannot be null.");
        }
        Validator.requireValidPassword(password);
        if (userRepository.findByUsername(validUsername).isPresent()) {
            throw new DuplicateUsernameException(validUsername);
        }
        User user = User.builder()
                .username(validUsername)
                .displayName(validDisplayName)
                .passwordHash(authService.hashPassword(password))
                .role(role)
                .photoPath(photoPath)
                .build();
        User created = userRepository.insert(user);
        auditService.record(AuditEventType.USER_CREATED, actingUserId, actingUsername, created.username());
        return created;
    }

    public void setActive(long userId, boolean active, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (!active && userId == actingUserId) {
            throw new IllegalArgumentException("You cannot disable your own account.");
        }
        User user = requireById(userId);
        if (!active && user.role() == Role.ADMINISTRATOR && user.active() && !hasOtherActiveAdmin(userId)) {
            throw new IllegalStateException("Cannot disable the last active administrator.");
        }
        userRepository.update(user.toBuilder().active(active).build());
        auditService.record(active ? AuditEventType.USER_ENABLED : AuditEventType.USER_DISABLED,
                actingUserId, actingUsername, user.username());
    }

    public void resetPassword(long userId, char[] newPassword, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        Validator.requireValidPassword(newPassword);
        User user = requireById(userId);
        userRepository.update(user.toBuilder()
                .passwordHash(authService.hashPassword(newPassword))
                .failedLoginAttempts(0)
                .lastFailedLoginAt(null)
                .lockedUntil(null)
                .build());
        auditService.record(AuditEventType.USER_PASSWORD_RESET, actingUserId, actingUsername, user.username());
    }

    public void changeOwnPassword(long userId, char[] newPassword) {
        Validator.requireValidPassword(newPassword);
        User user = requireById(userId);
        if (!user.active()) {
            throw new UnauthorizedException("This account has been disabled.");
        }
        if (user.passwordHash() != null && BCrypt.verifyer().verify(newPassword, user.passwordHash()).verified) {
            throw new ValidationException("New password must be different from your current password");
        }
        userRepository.update(user.toBuilder()
                .passwordHash(authService.hashPassword(newPassword))
                .requiresPasswordChange(false)
                .failedLoginAttempts(0)
                .lastFailedLoginAt(null)
                .lockedUntil(null)
                .build());
        auditService.record(AuditEventType.USER_PASSWORD_RESET, user.id(), user.username(), "self password change");
    }

    public void changeRole(long userId, Role newRole, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (newRole == null) {
            throw new IllegalArgumentException("Role cannot be null.");
        }
        User user = requireById(userId);
        if (user.role() == Role.ADMINISTRATOR && newRole != Role.ADMINISTRATOR) {
            if (userId == actingUserId) {
                throw new IllegalArgumentException("You cannot remove your own administrator role.");
            }
            if (user.active() && !hasOtherActiveAdmin(userId)) {
                throw new IllegalStateException("Cannot demote the last active administrator.");
            }
        }
        userRepository.update(user.toBuilder().role(newRole).build());
        auditService.record(AuditEventType.USER_UPDATED, actingUserId, actingUsername,
                user.username() + " role -> " + newRole);
    }

    public void updateUser(long userId, String displayName, String photoPath, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        String validDisplayName = Validator.requireValidName(displayName, "Staff name");
        User user = requireById(userId);
        userRepository.update(user.toBuilder()
                .displayName(validDisplayName)
                .photoPath(photoPath)
                .build());
        auditService.record(AuditEventType.USER_UPDATED, actingUserId, actingUsername,
                user.username() + " profile info updated");
    }

    private boolean hasOtherActiveAdmin(long excludedUserId) {
        return userRepository.findAll().stream()
                .anyMatch(u -> u.active()
                        && u.role() == Role.ADMINISTRATOR
                        && u.id() != null
                        && !u.id().equals(excludedUserId));
    }

    private User requireById(long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("No user with id " + userId));
    }
}
