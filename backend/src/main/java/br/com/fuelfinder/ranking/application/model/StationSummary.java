package br.com.fuelfinder.ranking.application.model;

import java.util.Objects;
import java.util.UUID;

/**
 * O que o ranking mostra de um posto.
 *
 * @param temporarilyClosed operatingStatus TEMPORARILY_CLOSED
 */
public record StationSummary(
        UUID id,
        String name,
        String brand,
        String street,
        String city,
        String state,
        double latitude,
        double longitude,
        String operatingStatus,
        boolean temporarilyClosed
) {

    public StationSummary {
        Objects.requireNonNull(id, "Posto nao pode ser nulo.");
        Objects.requireNonNull(name, "Nome nao pode ser nulo.");
        Objects.requireNonNull(operatingStatus, "Situacao nao pode ser nula.");
    }
}
