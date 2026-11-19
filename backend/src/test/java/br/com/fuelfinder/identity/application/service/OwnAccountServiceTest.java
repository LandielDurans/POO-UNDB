package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.SessionNotFoundException;
import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OwnAccountServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-19T10:00:00Z");

    private UserRepository users;
    private AccountDirectory directory;
    private SessionRepository sessions;
    private OwnAccountService service;
    private User user;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        directory = mock(AccountDirectory.class);
        sessions = mock(SessionRepository.class);
        service = new OwnAccountService(users, directory, sessions, Clock.fixed(NOW, ZoneOffset.UTC));

        user = User.registerLocal(UserId.newId(), "Maria Silva", Email.of("maria@example.com"), NOW.minusSeconds(60));
        user.verifyEmail(NOW.minusSeconds(30));
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(directory.lock(user.getId())).thenReturn(true);
    }

    @Test
    void shouldRenameAndAuditOldAndNewName() {
        assertEquals("Maria Oliveira", service.rename(user.getId(), "  Maria Oliveira ").name());

        verify(users).save(user);
        ArgumentCaptor<AccountEvent> captor = ArgumentCaptor.forClass(AccountEvent.class);
        verify(directory).record(captor.capture());
        assertEquals(AccountEvent.Action.NAME_CHANGED, captor.getValue().action());
        assertEquals("Maria Silva", captor.getValue().previousValue());
        assertEquals("Maria Oliveira", captor.getValue().newValue());
        assertEquals(user.getId(), captor.getValue().actorId());
    }

    @Test
    void shouldIgnoreSameNameAndRejectInvalidOne() {
        service.rename(user.getId(), "Maria Silva");
        verify(users, never()).save(any());
        verify(directory, never()).record(any());

        assertThrows(IllegalArgumentException.class, () -> service.rename(user.getId(), "M"));
    }

    @Test
    void shouldRevokeOnlyOwnActiveSession() {
        UUID mine = UUID.randomUUID();
        when(sessions.revokeOwned(mine, user.getId(), NOW)).thenReturn(true);

        service.revokeSession(user.getId(), mine);

        assertThrows(SessionNotFoundException.class,
                () -> service.revokeSession(user.getId(), UUID.randomUUID()));
    }
}
