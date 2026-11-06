package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.InvalidManagerAccountException;
import br.com.fuelfinder.identity.application.exception.ManagerAccountNotFoundException;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StationManagerAccountsServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-05T10:00:00Z");
    private static final Email EMAIL = Email.of("gerente@example.com");

    private UserRepository users;
    private SessionRepository sessions;
    private StationManagerAccountsService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        sessions = mock(SessionRepository.class);
        service = new StationManagerAccountsService(users, sessions, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldFindOnlyEligibleAccounts() {
        User manager = user(UserStatus.ACTIVE, Set.of(UserRole.USER));
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(manager));
        assertEquals(manager.getId(), service.findAssignable(EMAIL));

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user(UserStatus.ACTIVE, Set.of(UserRole.USER, UserRole.ADMIN))));
        assertThrows(InvalidManagerAccountException.class, () -> service.findAssignable(EMAIL));

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user(UserStatus.BLOCKED, Set.of(UserRole.USER))));
        assertThrows(InvalidManagerAccountException.class, () -> service.findAssignable(EMAIL));

        when(users.findByEmail(EMAIL)).thenReturn(Optional.empty());
        assertThrows(ManagerAccountNotFoundException.class, () -> service.findAssignable(EMAIL));
    }

    @Test
    void shouldGrantRoleAndSave() {
        User manager = user(UserStatus.ACTIVE, Set.of(UserRole.USER));
        when(users.findById(manager.getId())).thenReturn(Optional.of(manager));

        service.grant(manager.getId());

        assertTrue(manager.getRoles().contains(UserRole.STATION_MANAGER));
        verify(users).save(manager);
        verifyNoInteractions(sessions);
    }

    @Test
    void shouldRevokeRoleAndEndEverySession() {
        User manager = user(UserStatus.ACTIVE, Set.of(UserRole.USER, UserRole.STATION_MANAGER));
        when(users.findById(manager.getId())).thenReturn(Optional.of(manager));

        service.revoke(manager.getId());

        assertFalse(manager.getRoles().contains(UserRole.STATION_MANAGER));
        verify(users).save(manager);
        verify(sessions).revokeAllForUser(manager.getId(), NOW);
    }

    private static User user(UserStatus status, Set<UserRole> roles) {
        return User.reconstitute(
                UserId.newId(),
                "Maria Silva",
                EMAIL,
                roles,
                status,
                NOW.minusSeconds(3600),
                NOW.minusSeconds(3600)
        );
    }
}
