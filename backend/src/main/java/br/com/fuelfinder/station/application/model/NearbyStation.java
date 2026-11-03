package br.com.fuelfinder.station.application.model;

import java.util.Objects;

/**
 * Posto encontrado por proximidade, com a distancia
 * em linha reta (geodesica) ate a posicao informada.
 */
public record NearbyStation(StationView view, double distanceMeters) {

    public NearbyStation {
        Objects.requireNonNull(view, "Posto nao pode ser nulo.");

        if (distanceMeters < 0) {
            throw new IllegalArgumentException("Distancia nao pode ser negativa.");
        }
    }
}
