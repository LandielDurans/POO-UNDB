package br.com.fuelfinder.identity.application.model;

import br.com.fuelfinder.identity.domain.enums.BlockReason;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Linha da auditoria de contas (2.2, 2.51, 2.54).
 */
public record AccountEvent(
        UUID id,
        UserId userId,
        UserId actorId,
        Action action,
        BlockReason reason,
        String note,
        String previousValue,
        String newValue,
        Instant occurredAt
) {

    public enum Action {
        ADMIN_GRANTED,
        ADMIN_REVOKED,
        BLOCKED,
        UNBLOCKED,
        NAME_CHANGED,
        PASSWORD_RESET
    }

    public AccountEvent {
        Objects.requireNonNull(id);
        Objects.requireNonNull(userId);
        Objects.requireNonNull(actorId);
        Objects.requireNonNull(action);
        Objects.requireNonNull(occurredAt);

        if ((action == Action.BLOCKED) != (reason != null)) {
            throw new IllegalArgumentException("So o bloqueio tem motivo, e ele e obrigatorio.");
        }
    }

    public static AccountEvent of(UserId userId, UserId actorId, Action action, Instant at) {
        return new AccountEvent(UUID.randomUUID(), userId, actorId, action, null, null, null, null, at);
    }

    public static AccountEvent blocked(UserId userId, UserId actorId, BlockReason reason, String note, Instant at) {
        return new AccountEvent(UUID.randomUUID(), userId, actorId, Action.BLOCKED, reason, note, null, null, at);
    }

    public static AccountEvent nameChanged(UserId userId, String previous, String next, Instant at) {
        return new AccountEvent(UUID.randomUUID(), userId, userId, Action.NAME_CHANGED, null, null, previous, next, at);
    }
}
