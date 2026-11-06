package br.com.fuelfinder.fuel.application.port.out;

import br.com.fuelfinder.fuel.application.model.FuelStation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Postos e gerentes, que ficam no modulo de postos.
 */
public interface FuelStations {

    Optional<FuelStation> findActive(UUID stationId);

    List<UUID> activeInCity(String city, String state);

    /**
     * Posto do gerente.
     *
     * @throws br.com.fuelfinder.station.application.exception.NotAStationManagerException
     */
    UUID managedBy(UUID managerId);
}
