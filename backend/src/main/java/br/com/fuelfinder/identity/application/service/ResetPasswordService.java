package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.InvalidPasswordResetTokenException;
import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.port.in.ResetPasswordUseCase;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.LocalCredentialRepository;
import br.com.fuelfinder.identity.application.port.out.PasswordHasher;
import br.com.fuelfinder.identity.application.port.out.PasswordResetTokenRepository;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.application.port.out.VerificationTokenDigester;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public final class ResetPasswordService implements ResetPasswordUseCase {

    static final int MAX_TOKEN_LENGTH = 512;

    private final PasswordPolicy policy;
    private final PasswordHasher hasher;
    private final VerificationTokenDigester digester;
    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final LocalCredentialRepository credentials;
    private final SessionRepository sessions;
    private final AccountDirectory directory;
    private final Clock clock;

    public ResetPasswordService(
            PasswordPolicy policy,
            PasswordHasher hasher,
            VerificationTokenDigester digester,
            PasswordResetTokenRepository tokens,
            UserRepository users,
            LocalCredentialRepository credentials,
            SessionRepository sessions,
            AccountDirectory directory,
            Clock clock
    ) {
        this.policy = Objects.requireNonNull(policy);
        this.hasher = Objects.requireNonNull(hasher);
        this.digester = Objects.requireNonNull(digester);
        this.tokens = Objects.requireNonNull(tokens);
        this.users = Objects.requireNonNull(users);
        this.credentials = Objects.requireNonNull(credentials);
        this.sessions = Objects.requireNonNull(sessions);
        this.directory = Objects.requireNonNull(directory);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void reset(String token, String newPassword) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            throw new InvalidPasswordResetTokenException();
        }

        // Antes de consumir: uma senha fraca nao queima o link.
        policy.validate(newPassword);

        Instant now = clock.instant();
        UserId userId = tokens.consume(digester.digest(token), now)
                .orElseThrow(InvalidPasswordResetTokenException::new);

        // Conta bloqueada nao recupera o acesso por aqui. A
        // excecao desfaz a transacao, inclusive o consumo.
        boolean active = users.findById(userId)
                .map(user -> user.getStatus() == UserStatus.ACTIVE)
                .orElse(false);

        if (!active) {
            throw new InvalidPasswordResetTokenException();
        }

        credentials.save(userId, hasher.hash(newPassword));
        tokens.revokePending(userId, now);

        // Quem roubou uma sessao perde o acesso junto com a senha antiga.
        sessions.revokeAllForUser(userId, now);
        directory.record(AccountEvent.of(userId, userId, AccountEvent.Action.PASSWORD_RESET, now));
    }
}
