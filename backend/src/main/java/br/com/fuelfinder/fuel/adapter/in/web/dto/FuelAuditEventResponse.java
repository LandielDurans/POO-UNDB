package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.time.Instant;
import java.util.UUID;

public record FuelAuditEventResponse(
        FuelType fuel,
        String action,
        UUID actorId,
        String details,
        Instant occurredAt
) {

    public static FuelAuditEventResponse of(FuelAuditEntry entry) {
        return new FuelAuditEventResponse(
                entry.fuel(),
                entry.action().name(),
                entry.actorId(),
                entry.details(),
                entry.occurredAt()
        );
    }
}
