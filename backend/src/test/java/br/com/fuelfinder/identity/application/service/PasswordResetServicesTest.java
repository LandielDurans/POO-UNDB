package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.InvalidPasswordResetTokenException;
import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.PasswordHash;
import br.com.fuelfinder.identity.application.model.PasswordResetEmail;
import br.com.fuelfinder.identity.application.model.VerificationTokenDigest;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.LocalCredentialRepository;
import br.com.fuelfinder.identity.application.port.out.PasswordHasher;
import br.com.fuelfinder.identity.application.port.out.PasswordResetTokenRepository;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.application.port.out.VerificationTokenDigester;
import br.com.fuelfinder.identity.application.port.out.VerificationTokenGenerator;
import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Preparo do link e troca da senha, com as portas
 * simuladas.
 */
class PasswordResetServicesTest {

    private static final Instant NOW = Instant.parse("2026-11-19T10:00:00Z");
    private static final Email EMAIL = Email.of("maria@example.com");
    private static final String TOKEN = "token-bruto-de-teste";
    private static final VerificationTokenDigest DIGEST = new VerificationTokenDigest("a".repeat(64));

    private UserRepository users;
    private LocalCredentialRepository credentials;
    private PasswordResetTokenRepository tokens;
    private AccountDirectory directory;
    private SessionRepository sessions;
    private PasswordHasher hasher;
    private VerificationTokenDigester digester;

    private PreparePasswordResetService prepare;
    private ResetPasswordService reset;
    private User user;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        credentials = mock(LocalCredentialRepository.class);
        tokens = mock(PasswordResetTokenRepository.class);
        directory = mock(AccountDirectory.class);
        sessions = mock(SessionRepository.class);
        hasher = mock(PasswordHasher.class);
        digester = mock(VerificationTokenDigester.class);
        VerificationTokenGenerator generator = () -> TOKEN;
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        prepare = new PreparePasswordResetService(users, credentials, tokens, directory, generator, digester,
                Duration.ofMinutes(30), Duration.ofMinutes(2), clock);
        reset = new ResetPasswordService(new PasswordPolicy(), hasher, digester, tokens, users, credentials,
                sessions, directory, clock);

        user = account(UserStatus.ACTIVE);
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(credentials.findPasswordHashByUserId(user.getId())).thenReturn(Optional.of(new PasswordHash("hash")));
        when(digester.digest(TOKEN)).thenReturn(DIGEST);
        when(hasher.hash(any())).thenReturn(new PasswordHash("novo-hash"));
    }

    @Test
    void shouldIssueThirtyMinuteTokenForActiveAccount() {
        PasswordResetEmail email = prepare.prepare(EMAIL).orElseThrow();

        assertEquals(TOKEN, email.token());
        assertEquals(EMAIL, email.recipient());
        assertEquals(NOW.plus(Duration.ofMinutes(30)), email.expiresAt());
        assertFalse(email.toString().contains(TOKEN));

        verify(directory).lock(user.getId());
        verify(tokens).issue(user.getId(), DIGEST, NOW, NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void shouldIssueNothingForUnknownInactiveOrPasswordlessAccounts() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.empty());
        assertTrue(prepare.prepare(EMAIL).isEmpty());

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(account(UserStatus.BLOCKED)));
        assertTrue(prepare.prepare(EMAIL).isEmpty());

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(account(UserStatus.PENDING_VERIFICATION)));
        assertTrue(prepare.prepare(EMAIL).isEmpty());

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(credentials.findPasswordHashByUserId(user.getId())).thenReturn(Optional.empty());
        assertTrue(prepare.prepare(EMAIL).isEmpty());

        verify(tokens, never()).issue(any(), any(), any(), any());
    }

    @Test
    void shouldWaitTwoMinutesBetweenEmails() {
        when(tokens.lastIssuedAt(user.getId())).thenReturn(Optional.of(NOW.minusSeconds(119)));
        assertTrue(prepare.prepare(EMAIL).isEmpty());

        when(tokens.lastIssuedAt(user.getId())).thenReturn(Optional.of(NOW.minusSeconds(120)));
        assertTrue(prepare.prepare(EMAIL).isPresent());
    }

    @Test
    void shouldChangePasswordEndSessionsAndAudit() {
        when(tokens.consume(DIGEST, NOW)).thenReturn(Optional.of(user.getId()));

        reset.reset(TOKEN, "NovaSenha2026");

        verify(credentials).save(user.getId(), new PasswordHash("novo-hash"));
        verify(tokens).revokePending(user.getId(), NOW);
        verify(sessions).revokeAllForUser(user.getId(), NOW);

        ArgumentCaptor<AccountEvent> event = ArgumentCaptor.forClass(AccountEvent.class);
        verify(directory).record(event.capture());
        assertEquals(AccountEvent.Action.PASSWORD_RESET, event.getValue().action());
        assertEquals(user.getId(), event.getValue().actorId());
    }

    @Test
    void shouldNotBurnTheTokenWithAWeakPassword() {
        assertThrows(IllegalArgumentException.class, () -> reset.reset(TOKEN, "curta"));

        verify(tokens, never()).consume(any(), any());
    }

    @Test
    void shouldRejectUnknownTokensAndBlockedAccounts() {
        when(tokens.consume(DIGEST, NOW)).thenReturn(Optional.empty());
        assertThrows(InvalidPasswordResetTokenException.class, () -> reset.reset(TOKEN, "NovaSenha2026"));
        assertThrows(InvalidPasswordResetTokenException.class, () -> reset.reset(" ", "NovaSenha2026"));

        User blocked = account(UserStatus.BLOCKED);
        when(users.findById(blocked.getId())).thenReturn(Optional.of(blocked));
        when(tokens.consume(DIGEST, NOW)).thenReturn(Optional.of(blocked.getId()));
        assertThrows(InvalidPasswordResetTokenException.class, () -> reset.reset(TOKEN, "NovaSenha2026"));

        verify(credentials, never()).save(any(), any());
        verifyNoInteractions(sessions);
    }

    private static User account(UserStatus status) {
        return User.reconstitute(
                UserId.newId(),
                "Maria Silva",
                EMAIL,
                Set.of(UserRole.USER),
                status,
                NOW.minusSeconds(3600),
                NOW.minusSeconds(60)
        );
    }
}
