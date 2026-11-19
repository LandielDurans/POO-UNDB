package br.com.fuelfinder.identity.adapter.in.web.dto;

import br.com.fuelfinder.identity.application.model.AccountEvent;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Account audit entry (2.54)")
public record AccountEventResponse(
        UUID id,
        @Schema(description = "Who made the change") UUID actorId,
        @Schema(example = "BLOCKED") String action,
        @Schema(example = "SPAM", description = "Only for BLOCKED") String reason,
        String note,
        @Schema(description = "Only for NAME_CHANGED") String previousValue,
        @Schema(description = "Only for NAME_CHANGED") String newValue,
        Instant occurredAt
) {

    public static AccountEventResponse of(AccountEvent event) {
        return new AccountEventResponse(
                event.id(),
                event.actorId().value(),
                event.action().name(),
                event.reason() == null ? null : event.reason().name(),
                event.note(),
                event.previousValue(),
                event.newValue(),
                event.occurredAt()
        );
    }
}
