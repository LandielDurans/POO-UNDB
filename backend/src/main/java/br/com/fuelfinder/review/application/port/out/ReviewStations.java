package br.com.fuelfinder.review.application.port.out;

import java.util.UUID;

/**
 * Postos, do modulo de postos.
 */
public interface ReviewStations {

    boolean isActive(UUID stationId);
}
