package br.com.fuelfinder.review.application.model;

import br.com.fuelfinder.review.domain.enums.ModerationReason;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Auditoria da moderacao (2.38).
 */
public record ModerationEvent(
        UUID reviewId,
        String action,
        UUID actorId,
        ModerationReason reason,
        String note,
        Instant occurredAt
) {

    public ModerationEvent {
        Objects.requireNonNull(reviewId, "Avaliacao nao pode ser nula.");
        Objects.requireNonNull(action, "Acao nao pode ser nula.");
        Objects.requireNonNull(actorId, "Ator nao pode ser nulo.");
        Objects.requireNonNull(reason, "Motivo nao pode ser nulo.");
        Objects.requireNonNull(occurredAt, "Data nao pode ser nula.");
    }
}
