package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.AccountActionNotAllowedException;
import br.com.fuelfinder.identity.application.exception.AccountNotFoundException;
import br.com.fuelfinder.identity.application.exception.InvalidAccountStateException;
import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.domain.enums.BlockReason;
import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AccountAdministrationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-19T10:00:00Z");

    private UserRepository users;
    private AccountDirectory directory;
    private SessionRepository sessions;
    private AccountAdministrationService service;

    private User superAdmin;
    private User admin;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        directory = mock(AccountDirectory.class);
        sessions = mock(SessionRepository.class);
        service = new AccountAdministrationService(users, directory, sessions, Clock.fixed(NOW, ZoneOffset.UTC));

        superAdmin = stored(UserStatus.ACTIVE, UserRole.ADMIN, UserRole.SUPER_ADMIN);
        admin = stored(UserStatus.ACTIVE, UserRole.ADMIN);
    }

    @Test
    void shouldLockThenPromoteAndAudit() {
        User target = stored(UserStatus.ACTIVE);

        service.grantAdmin(target.getId(), superAdmin.getId());

        InOrder order = inOrder(directory, users);
        order.verify(directory).lock(target.getId());
        order.verify(users).save(target);
        assertTrue(target.getRoles().contains(UserRole.ADMIN));

        AccountEvent event = recorded();
        assertEquals(AccountEvent.Action.ADMIN_GRANTED, event.action());
        assertEquals(superAdmin.getId(), event.actorId());
        assertEquals(NOW, event.occurredAt());

        // O papel chega na proxima renovacao: as sessoes ficam.
        verifyNoInteractions(sessions);

        // Repetir nao grava nem audita de novo.
        clearInvocations(users, directory);
        service.grantAdmin(target.getId(), superAdmin.getId());
        verify(users, never()).save(any());
        verify(directory, never()).record(any());
    }

    @Test
    void shouldAllowOnlySuperAdminToChangeTheAdminRole() {
        User target = stored(UserStatus.ACTIVE);

        assertThrows(AccountActionNotAllowedException.class,
                () -> service.grantAdmin(target.getId(), admin.getId()));
        assertThrows(AccountActionNotAllowedException.class,
                () -> service.revokeAdmin(admin.getId(), stored(UserStatus.ACTIVE).getId()));
        assertThrows(AccountActionNotAllowedException.class,
                () -> service.revokeAdmin(superAdmin.getId(), superAdmin.getId()));

        verify(users, never()).save(any());
    }

    @Test
    void shouldRejectPromotionOfManagersAndInactiveAccounts() {
        User manager = stored(UserStatus.ACTIVE, UserRole.STATION_MANAGER);
        User pending = stored(UserStatus.PENDING_VERIFICATION);

        assertThrows(InvalidAccountStateException.class,
                () -> service.grantAdmin(manager.getId(), superAdmin.getId()));
        assertThrows(InvalidAccountStateException.class,
                () -> service.grantAdmin(pending.getId(), superAdmin.getId()));
        assertThrows(AccountNotFoundException.class,
                () -> service.grantAdmin(UserId.newId(), superAdmin.getId()));
    }

    @Test
    void shouldRevokeAdminAndEndSessions() {
        service.revokeAdmin(admin.getId(), superAdmin.getId());

        assertEquals(Set.of(UserRole.USER), admin.getRoles());
        assertEquals(AccountEvent.Action.ADMIN_REVOKED, recorded().action());
        verify(sessions).revokeAllForUser(admin.getId(), NOW);
    }

    @Test
    void shouldBlockWithReasonAndEndSessions() {
        User target = stored(UserStatus.ACTIVE);

        service.block(target.getId(), admin.getId(), BlockReason.SPAM, "  Anuncios repetidos  ");

        assertEquals(UserStatus.BLOCKED, target.getStatus());
        AccountEvent event = recorded();
        assertEquals(AccountEvent.Action.BLOCKED, event.action());
        assertEquals(BlockReason.SPAM, event.reason());
        assertEquals("Anuncios repetidos", event.note());
        verify(sessions).revokeAllForUser(target.getId(), NOW);

        assertThrows(InvalidAccountStateException.class,
                () -> service.block(target.getId(), admin.getId(), BlockReason.SPAM, null));

        service.unblock(target.getId(), admin.getId());
        assertEquals(UserStatus.ACTIVE, target.getStatus());

        assertThrows(InvalidAccountStateException.class,
                () -> service.unblock(target.getId(), admin.getId()));
    }

    @Test
    void shouldRequireNoteForOtherAndRespectWhoBlocksWhom() {
        User target = stored(UserStatus.ACTIVE);

        assertThrows(IllegalArgumentException.class,
                () -> service.block(target.getId(), admin.getId(), BlockReason.OTHER, "  "));
        assertThrows(AccountActionNotAllowedException.class,
                () -> service.block(stored(UserStatus.ACTIVE, UserRole.ADMIN).getId(),
                        admin.getId(), BlockReason.SPAM, null));
        assertThrows(AccountActionNotAllowedException.class,
                () -> service.block(admin.getId(), admin.getId(), BlockReason.SPAM, null));

        verify(users, never()).save(any());
        verifyNoInteractions(sessions);
    }

    @Test
    void shouldValidatePaging() {
        assertThrows(IllegalArgumentException.class,
                () -> service.search(new AccountQuery(null, null, null, 0, 101)));
        assertThrows(IllegalArgumentException.class,
                () -> service.events(admin.getId(), -1, 20));
    }

    private AccountEvent recorded() {
        ArgumentCaptor<AccountEvent> captor = ArgumentCaptor.forClass(AccountEvent.class);
        verify(directory).record(captor.capture());
        return captor.getValue();
    }

    private User stored(UserStatus status, UserRole... roles) {
        Set<UserRole> all = new HashSet<>(Set.of(roles));
        all.add(UserRole.USER);

        UserId id = UserId.newId();
        User user = User.reconstitute(
                id,
                "Conta Teste",
                Email.of("conta-" + id.value() + "@example.com"),
                all,
                status,
                NOW.minusSeconds(3600),
                NOW.minusSeconds(60)
        );

        when(users.findById(id)).thenReturn(Optional.of(user));
        when(directory.lock(id)).thenReturn(true);

        return user;
    }
}
