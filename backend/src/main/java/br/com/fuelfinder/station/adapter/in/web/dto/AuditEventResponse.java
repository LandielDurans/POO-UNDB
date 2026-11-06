package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.application.model.StationAuditEntry;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(String action, UUID actorId, String details, Instant occurredAt) {

    public static AuditEventResponse of(StationAuditEntry entry) {
        return new AuditEventResponse(
                entry.action().name(),
                entry.actorId(),
                entry.details(),
                entry.occurredAt()
        );
    }
}
