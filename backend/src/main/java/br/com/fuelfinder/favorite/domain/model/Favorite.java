package br.com.fuelfinder.favorite.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Um posto na lista de favoritos de um usuario (2.40).
 */
public record Favorite(UUID userId, UUID stationId, Instant addedAt) {

    public Favorite {
        Objects.requireNonNull(userId, "Usuario nao pode ser nulo.");
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(addedAt, "Data nao pode ser nula.");
    }
}
