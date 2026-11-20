package br.com.fuelfinder.identity.adapter.in.web.dto;

import br.com.fuelfinder.identity.application.model.SessionView;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Active session of a device or browser")
public record SessionResponse(
        UUID id,
        Instant createdAt,
        @Schema(description = "Last token renewal") Instant lastRefreshedAt,
        Instant expiresAt,
        @Schema(description = "True for the session of the token that made this request") boolean current
) {

    public static SessionResponse of(SessionView session, String currentSessionId) {
        return new SessionResponse(
                session.id(),
                session.createdAt(),
                session.lastRefreshedAt(),
                session.expiresAt(),
                session.id().toString().equals(currentSessionId)
        );
    }
}
