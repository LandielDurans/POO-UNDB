package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.InvalidManagerAccountException;
import br.com.fuelfinder.identity.application.exception.ManagerAccountNotFoundException;
import br.com.fuelfinder.identity.application.port.in.StationManagerAccountsUseCase;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class StationManagerAccountsService
        implements StationManagerAccountsUseCase {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final Clock clock;

    public StationManagerAccountsService(
            UserRepository userRepository,
            SessionRepository sessionRepository,
            Clock clock
    ) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.sessionRepository = Objects.requireNonNull(sessionRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public UserId findAssignable(Email email) {
        Objects.requireNonNull(email, "Email nao pode ser nulo.");

        User user = userRepository.findByEmail(email)
                .orElseThrow(ManagerAccountNotFoundException::new);

        if (!user.canBecomeStationManager()) {
            throw new InvalidManagerAccountException();
        }

        return user.getId();
    }

    @Override
    public void grant(UserId userId) {
        User user = load(userId);

        if (!user.canBecomeStationManager()) {
            throw new InvalidManagerAccountException();
        }

        user.grantStationManagerRole(now(user));
        userRepository.save(user);
    }

    @Override
    public void revoke(UserId userId) {
        User user = load(userId);
        Instant now = now(user);

        user.revokeStationManagerRole(now);
        userRepository.save(user);

        sessionRepository.revokeAllForUser(userId, now);
    }

    @Override
    public Optional<AccountSummary> summary(UserId userId) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");

        return userRepository.findById(userId)
                .filter(user -> user.getStatus() != UserStatus.DELETED)
                .map(user -> new AccountSummary(
                        user.getId(),
                        user.getName(),
                        user.getEmail().orElseThrow()
                ));
    }

    private User load(UserId userId) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");

        return userRepository.findById(userId)
                .orElseThrow(ManagerAccountNotFoundException::new);
    }

    // O relogio pode estar um pouco atras da ultima
    // gravacao do usuario (outra instancia, ajuste NTP).
    private Instant now(User user) {
        Instant now = clock.instant();

        return now.isBefore(user.getUpdatedAt()) ? user.getUpdatedAt() : now;
    }
}
