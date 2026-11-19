package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.AccountNotFoundException;
import br.com.fuelfinder.identity.application.exception.InvalidAccountStateException;
import br.com.fuelfinder.identity.application.exception.SessionNotFoundException;
import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.SessionView;
import br.com.fuelfinder.identity.application.model.UserProfile;
import br.com.fuelfinder.identity.application.port.in.ManageOwnAccountUseCase;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class OwnAccountService implements ManageOwnAccountUseCase {

    private final UserRepository users;
    private final AccountDirectory directory;
    private final SessionRepository sessions;
    private final Clock clock;

    public OwnAccountService(
            UserRepository users,
            AccountDirectory directory,
            SessionRepository sessions,
            Clock clock
    ) {
        this.users = Objects.requireNonNull(users);
        this.directory = Objects.requireNonNull(directory);
        this.sessions = Objects.requireNonNull(sessions);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public UserProfile rename(UserId userId, String name) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");

        if (!directory.lock(userId)) {
            throw new AccountNotFoundException();
        }

        User user = users.findById(userId).orElseThrow(AccountNotFoundException::new);

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidAccountStateException("Somente conta ativa pode alterar o perfil.");
        }

        String previous = user.getName();
        Instant now = clock.instant();
        Instant at = now.isBefore(user.getUpdatedAt()) ? user.getUpdatedAt() : now;

        // Nome invalido: IllegalArgumentException, respondida com 400.
        user.changeName(name, at);

        if (!previous.equals(user.getName())) {
            users.save(user);
            directory.record(AccountEvent.nameChanged(userId, previous, user.getName(), at));
        }

        return UserProfile.of(user);
    }

    @Override
    public List<SessionView> sessions(UserId userId) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");

        return sessions.activeFor(userId, clock.instant());
    }

    @Override
    public void revokeSession(UserId userId, UUID sessionId) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");
        Objects.requireNonNull(sessionId, "SessionId nao pode ser nulo.");

        if (!sessions.revokeOwned(sessionId, userId, clock.instant())) {
            throw new SessionNotFoundException();
        }
    }
}
