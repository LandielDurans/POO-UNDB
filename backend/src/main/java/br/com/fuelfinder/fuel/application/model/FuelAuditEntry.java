package br.com.fuelfinder.fuel.application.model;

import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Auditoria do dominio de combustiveis (2.54). Cada
 * preco publicado tambem fica no historico de precos.
 */
public record FuelAuditEntry(
        UUID stationId,
        FuelType fuel,
        Action action,
        UUID actorId,
        String details,
        Instant occurredAt
) {

    public enum Action {
        /** Preco fora da faixa recusado ate a confirmacao (2.23). */
        OUTLIER_FLAGGED,
        /** Preco fora da faixa publicado com confirmacao. */
        OUTLIER_CONFIRMED,
        MARKED_UNAVAILABLE,
        REACTIVATED
    }

    public FuelAuditEntry {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(action, "Acao nao pode ser nula.");
        Objects.requireNonNull(actorId, "Ator nao pode ser nulo.");
        Objects.requireNonNull(occurredAt, "Data nao pode ser nula.");
    }
}
