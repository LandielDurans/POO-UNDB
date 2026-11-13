package br.com.fuelfinder.favorite.application.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Posto favorito com os dados para a lista.
 */
public record FavoriteStation(
        UUID stationId,
        String name,
        String brand,
        String street,
        String city,
        String state,
        double latitude,
        double longitude,
        String operatingStatus,
        Instant addedAt
) {

    public FavoriteStation {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(addedAt, "Data nao pode ser nula.");
    }
}
