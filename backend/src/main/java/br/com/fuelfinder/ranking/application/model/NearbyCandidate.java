package br.com.fuelfinder.ranking.application.model;

import java.util.Objects;

public record NearbyCandidate(StationSummary station, double distanceMeters) {

    public NearbyCandidate {
        Objects.requireNonNull(station, "Posto nao pode ser nulo.");
    }
}
