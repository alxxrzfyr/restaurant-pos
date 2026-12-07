package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.exception.AuthenticationException;
import com.restaurant.pos.exception.DuplicateUsernameException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.repository.UserRepository;
import com.restaurant.pos.security.LoginRateLimiter;
import com.restaurant.pos.testutil.InMemoryAuditEventRepository;
import com.restaurant.pos.testutil.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceTest {

    private InMemoryUserRepository userRepository;
    private AuditService auditService;
    private AuthService authService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        userRepository.insert(User.builder().id(1L).username("admin").displayName("Admin").role(Role.ADMINISTRATOR).passwordHash("hash").active(true).build());
        auditService = new AuditService(new InMemoryAuditEventRepository());
        LoginRateLimiter rateLimiter = LoginRateLimiter.createDefault();
        authService = new AuthService(userRepository, auditService, new AppConfig(), rateLimiter);
        userService = new UserService(userRepository, authService, auditService);
    }

    @Test
    void createRejectsDuplicateUsername() {
        userService.create("cashier1", "Cashier One", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");

        assertThrows(DuplicateUsernameException.class, () -> userService.create(
                "cashier1", "Another Name", "pass5678".toCharArray(), Role.CASHIER, 1L, "admin"));
    }

    @Test
    void setActiveDisablesAccountWithoutDeletingIt() {
        User created = userService.create("cashier1", "Cashier One", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");

        userService.setActive(created.id(), false, 1L, "admin");

        User reloaded = userRepository.findById(created.id()).orElseThrow();
        assertFalse(reloaded.active());
        assertTrue(userRepository.findAll().contains(reloaded));
    }

    @Test
    void resetPasswordAllowsLoginWithNewPasswordOnly() {
        User created = userService.create("cashier1", "Cashier One", "oldPassword".toCharArray(), Role.CASHIER, 1L, "admin");

        userService.resetPassword(created.id(), "newPassword".toCharArray(), 1L, "admin");

        assertThrows(Exception.class, () -> authService.login("cashier1", "oldPassword".toCharArray()));
        User loggedIn = authService.login("cashier1", "newPassword".toCharArray());
        assertEquals("cashier1", loggedIn.username());
    }

    @Test
    void changeRolePromotesUserToAdministrator() {
        User created = userService.create("cashier1", "Cashier One", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");

        userService.changeRole(created.id(), Role.ADMINISTRATOR, 1L, "admin");

        assertEquals(Role.ADMINISTRATOR, userRepository.findById(created.id()).orElseThrow().role());
    }

    @Test
    void changeOwnPasswordClearsForceFlagAndAllowsLoginWithNewPassword() {
        User cashier = userRepository.insert(User.builder()
                .username("cashier_temp")
                .displayName("Cashier Temp")
                .passwordHash(authService.hashPassword("tempPass123".toCharArray()))
                .role(Role.CASHIER)
                .active(true)
                .requiresPasswordChange(true)
                .build());

        userService.changeOwnPassword(cashier.id(), "newPass456".toCharArray());

        User reloaded = userRepository.findById(cashier.id()).orElseThrow();
        assertFalse(reloaded.requiresPasswordChange());
        assertThrows(AuthenticationException.class, () -> authService.login("cashier_temp", "tempPass123".toCharArray()));
        User loggedIn = authService.login("cashier_temp", "newPass456".toCharArray());
        assertFalse(loggedIn.requiresPasswordChange());
    }

    @Test
    void createAllowsUsernamesContainingUnderscores() {
        User created = userService.create(
                "cashier_01", "Cashier Zero One", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");

        assertEquals("cashier_01", created.username());
        assertTrue(userRepository.findByUsername("cashier_01").isPresent());
    }

    @Test
    void setActiveRejectsSelfDisableAndDisablingLastActiveAdmin() {
        assertThrows(IllegalArgumentException.class, () -> userService.setActive(1L, false, 1L, "admin"));
        assertTrue(userRepository.findById(1L).orElseThrow().active());

        UserService isolatedService = userServiceWithSinglePersistedAdmin(99L);
        assertThrows(IllegalStateException.class, () -> isolatedService.setActive(1L, false, 99L, "external_admin"));
        assertTrue(userRepository.findById(1L).orElseThrow().active());
    }

    @Test
    void changeRoleRejectsSelfDemotionAndDemotingLastActiveAdmin() {
        assertThrows(IllegalArgumentException.class,
                () -> userService.changeRole(1L, Role.CASHIER, 1L, "admin"));
        assertEquals(Role.ADMINISTRATOR, userRepository.findById(1L).orElseThrow().role());

        UserService isolatedService = userServiceWithSinglePersistedAdmin(99L);
        assertThrows(IllegalStateException.class,
                () -> isolatedService.changeRole(1L, Role.CASHIER, 99L, "external_admin"));
        assertEquals(Role.ADMINISTRATOR, userRepository.findById(1L).orElseThrow().role());
    }

    @Test
    void createRejectsCaseInsensitiveDuplicateUsername() {
        userService.create("cashier1", "Cashier One", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");

        assertThrows(DuplicateUsernameException.class, () -> userService.create(
                "Cashier1", "Another Name", "pass5678".toCharArray(), Role.CASHIER, 1L, "admin"));
    }

    @Test
    void createAndUpdateRejectNumbersOnlyDisplayName() {
        assertThrows(ValidationException.class, () -> userService.create(
                "cashier2", "12345", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin"));

        User created = userService.create(
                "cashier2", "Cashier Two", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");
        assertThrows(ValidationException.class, () -> userService.updateUser(
                created.id(), "12345", null, 1L, "admin"));
    }

    @Test
    void createResetAndChangeOwnPasswordRejectWhitespaceOnlyPassword() {
        assertThrows(ValidationException.class, () -> userService.create(
                "cashier3", "Cashier Three", "      ".toCharArray(), Role.CASHIER, 1L, "admin"));

        User created = userService.create(
                "cashier3", "Cashier Three", "pass1234".toCharArray(), Role.CASHIER, 1L, "admin");

        assertThrows(ValidationException.class, () -> userService.resetPassword(
                created.id(), "      ".toCharArray(), 1L, "admin"));
        assertThrows(ValidationException.class, () -> userService.changeOwnPassword(
                created.id(), "      ".toCharArray()));
    }

    @Test
    void changeOwnPasswordRejectsReusingCurrentPassword() {
        User created = userService.create(
                "cashier4", "Cashier Four", "currentPass1".toCharArray(), Role.CASHIER, 1L, "admin");

        assertThrows(ValidationException.class, () -> userService.changeOwnPassword(
                created.id(), "currentPass1".toCharArray()));
    }

    private UserService userServiceWithSinglePersistedAdmin(long externalActingAdminId) {
        User externalAdmin = User.builder()
                .id(externalActingAdminId)
                .username("external_admin")
                .displayName("External Admin")
                .passwordHash("hash")
                .role(Role.ADMINISTRATOR)
                .active(true)
                .build();
        UserRepository singleAdminViewRepo = new UserRepository() {
            @Override
            public Optional<User> findById(long id) {
                if (id == externalActingAdminId) {
                    return Optional.of(externalAdmin);
                }
                return userRepository.findById(id);
            }

            @Override
            public Optional<User> findByUsername(String username) {
                return userRepository.findByUsername(username);
            }

            @Override
            public List<User> findAll() {
                return userRepository.findAll();
            }

            @Override
            public User insert(User user) {
                return userRepository.insert(user);
            }

            @Override
            public void update(User user) {
                userRepository.update(user);
            }
        };
        AuthService delegateAuth = new AuthService(
                singleAdminViewRepo, auditService, new AppConfig(), LoginRateLimiter.createDefault());
        return new UserService(singleAdminViewRepo, delegateAuth, auditService);
    }
}
