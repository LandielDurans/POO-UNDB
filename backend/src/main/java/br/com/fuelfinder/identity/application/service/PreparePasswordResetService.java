package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.model.PasswordResetEmail;
import br.com.fuelfinder.identity.application.model.VerificationTokenDigest;
import br.com.fuelfinder.identity.application.port.in.PreparePasswordResetUseCase;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.LocalCredentialRepository;
import br.com.fuelfinder.identity.application.port.out.PasswordResetTokenRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.application.port.out.VerificationTokenDigester;
import br.com.fuelfinder.identity.application.port.out.VerificationTokenGenerator;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class PreparePasswordResetService implements PreparePasswordResetUseCase {

    private final UserRepository users;
    private final LocalCredentialRepository credentials;
    private final PasswordResetTokenRepository tokens;
    private final AccountDirectory directory;
    private final VerificationTokenGenerator generator;
    private final VerificationTokenDigester digester;
    private final Duration tokenTtl;
    private final Duration minInterval;
    private final Clock clock;

    public PreparePasswordResetService(
            UserRepository users,
            LocalCredentialRepository credentials,
            PasswordResetTokenRepository tokens,
            AccountDirectory directory,
            VerificationTokenGenerator generator,
            VerificationTokenDigester digester,
            Duration tokenTtl,
            Duration minInterval,
            Clock clock
    ) {
        this.users = Objects.requireNonNull(users);
        this.credentials = Objects.requireNonNull(credentials);
        this.tokens = Objects.requireNonNull(tokens);
        this.directory = Objects.requireNonNull(directory);
        this.generator = Objects.requireNonNull(generator);
        this.digester = Objects.requireNonNull(digester);
        this.tokenTtl = requirePositive(tokenTtl, "Validade do token");
        this.minInterval = Objects.requireNonNull(minInterval);
        this.clock = Objects.requireNonNull(clock);

        if (minInterval.isNegative()) {
            throw new IllegalArgumentException("Intervalo minimo nao pode ser negativo.");
        }
    }

    @Override
    public Optional<PasswordResetEmail> prepare(Email email) {
        Objects.requireNonNull(email, "Email nao pode ser nulo.");

        Optional<User> found = users.findByEmail(email);

        // So conta ativa e com senha local: pendente precisa
        // verificar o e-mail antes, e bloqueada nao volta por aqui.
        if (found.isEmpty()
                || found.get().getStatus() != UserStatus.ACTIVE
                || credentials.findPasswordHashByUserId(found.get().getId()).isEmpty()) {
            return Optional.empty();
        }

        User user = found.get();

        // Dois pedidos simultaneos do mesmo e-mail nao furam o intervalo.
        directory.lock(user.getId());

        Instant now = clock.instant();
        Optional<Instant> last = tokens.lastIssuedAt(user.getId());

        // Evita encher a caixa de alguem com pedidos repetidos.
        if (last.isPresent() && now.isBefore(last.get().plus(minInterval))) {
            return Optional.empty();
        }

        String raw = Objects.requireNonNull(generator.generate(), "Gerador retornou token nulo.");
        VerificationTokenDigest digest = digester.digest(raw);
        Instant expiresAt = now.plus(tokenTtl);

        tokens.issue(user.getId(), digest, now, expiresAt);

        return Optional.of(new PasswordResetEmail(
                user.getEmail().orElseThrow(),
                user.getName(),
                raw,
                expiresAt
        ));
    }

    private static Duration requirePositive(Duration value, String name) {
        Objects.requireNonNull(value, name + " nao pode ser nula.");

        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " deve ser positiva.");
        }

        return value;
    }
}
