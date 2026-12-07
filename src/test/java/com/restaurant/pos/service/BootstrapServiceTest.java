package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.testutil.InMemoryAuditEventRepository;
import com.restaurant.pos.testutil.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BootstrapServiceTest {

    private InMemoryUserRepository userRepository;
    private AuthService authService;
    private BootstrapService bootstrapService;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        AuditService auditService = new AuditService(new InMemoryAuditEventRepository());
        authService = new AuthService(userRepository, auditService, new AppConfig(), null);
        bootstrapService = new BootstrapService(userRepository, authService);
    }

    @Test
    void ensureDefaultAdminExistsCreatesSingleAdminRequiringPasswordChange() {
        bootstrapService.ensureDefaultAdminExists();

        User firstAdmin = userRepository.findByUsername("admin").orElseThrow();
        assertEquals(Role.ADMINISTRATOR, firstAdmin.role());
        assertEquals("Administrator", firstAdmin.displayName());
        assertTrue(firstAdmin.active());
        assertTrue(firstAdmin.requiresPasswordChange());
        assertEquals(1, userRepository.findAll().size());

        User loggedIn = authService.login("admin", "admin123".toCharArray());
        assertEquals(firstAdmin.id(), loggedIn.id());

        bootstrapService.ensureDefaultAdminExists();

        assertEquals(1, userRepository.findAll().size());
        User afterSecondCall = userRepository.findByUsername("admin").orElseThrow();
        assertEquals(firstAdmin.id(), afterSecondCall.id());
        assertEquals(firstAdmin.passwordHash(), afterSecondCall.passwordHash());
    }
}
