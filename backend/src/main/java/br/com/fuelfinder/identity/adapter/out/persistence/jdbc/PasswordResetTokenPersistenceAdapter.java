package br.com.fuelfinder.identity.adapter.out.persistence.jdbc;

import br.com.fuelfinder.identity.application.model.VerificationTokenDigest;
import br.com.fuelfinder.identity.application.port.out.PasswordResetTokenRepository;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Tokens de redefinicao em JDBC. Roda na transacao do
 * caso de uso, aberta na configuracao.
 */
@Repository
public class PasswordResetTokenPersistenceAdapter implements PasswordResetTokenRepository {

    private final JdbcTemplate jdbc;

    public PasswordResetTokenPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public Optional<Instant> lastIssuedAt(UserId userId) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");

        return jdbc.query(
                """
                SELECT issued_at
                FROM identity_password_reset_tokens
                WHERE user_id = ?
                ORDER BY issued_at DESC
                LIMIT 1
                """,
                (rs, rowNum) -> rs.getTimestamp("issued_at").toInstant(),
                userId.value()
        ).stream().findFirst();
    }

    @Override
    public void issue(UserId userId, VerificationTokenDigest digest, Instant issuedAt, Instant expiresAt) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");
        Objects.requireNonNull(digest, "Digest nao pode ser nulo.");
        Objects.requireNonNull(issuedAt, "Emissao nao pode ser nula.");
        Objects.requireNonNull(expiresAt, "Expiracao nao pode ser nula.");

        // So o link mais novo vale.
        revokePending(userId, issuedAt);

        jdbc.update(
                """
                INSERT INTO identity_password_reset_tokens
                    (digest, user_id, issued_at, expires_at)
                VALUES (?, ?, ?, ?)
                """,
                digest.value(),
                userId.value(),
                Timestamp.from(issuedAt),
                Timestamp.from(expiresAt)
        );
    }

    @Override
    public Optional<UserId> consume(VerificationTokenDigest digest, Instant now) {
        Objects.requireNonNull(digest, "Digest nao pode ser nulo.");
        Objects.requireNonNull(now, "Instante atual nao pode ser nulo.");

        Timestamp time = Timestamp.from(now);

        List<UserId> consumed = jdbc.query(
                """
                UPDATE identity_password_reset_tokens
                SET consumed_at = ?
                WHERE digest = ?
                  AND consumed_at IS NULL
                  AND revoked_at IS NULL
                  AND expires_at > ?
                  AND issued_at <= ?
                RETURNING user_id
                """,
                (rs, rowNum) -> UserId.from(rs.getObject("user_id", UUID.class)),
                time,
                digest.value(),
                time,
                time
        );

        return consumed.stream().findFirst();
    }

    @Override
    public int revokePending(UserId userId, Instant now) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");
        Objects.requireNonNull(now, "Instante atual nao pode ser nulo.");

        return jdbc.update(
                """
                UPDATE identity_password_reset_tokens
                SET revoked_at = GREATEST(?, issued_at)
                WHERE user_id = ?
                  AND consumed_at IS NULL
                  AND revoked_at IS NULL
                """,
                Timestamp.from(now),
                userId.value()
        );
    }
}
