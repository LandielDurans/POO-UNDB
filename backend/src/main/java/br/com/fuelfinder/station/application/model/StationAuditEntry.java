package br.com.fuelfinder.station.application.model;

import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Registro de auditoria de uma acao sobre um posto.
 * O ator e o id do usuario autenticado que a executou.
 */
public record StationAuditEntry(
        StationId stationId,
        Action action,
        UUID actorId,
        String details,
        Instant occurredAt
) {

    public enum Action {
        CREATED,
        UPDATED,
        TEMPORARILY_CLOSED,
        REOPENED,
        INACTIVATED,
        MANAGER_ASSIGNED,
        MANAGER_REPLACED,
        MANAGER_REMOVED
    }

    public StationAuditEntry {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(action, "Acao nao pode ser nula.");
        Objects.requireNonNull(actorId, "Ator nao pode ser nulo.");
        Objects.requireNonNull(occurredAt, "Data nao pode ser nula.");
    }
}
