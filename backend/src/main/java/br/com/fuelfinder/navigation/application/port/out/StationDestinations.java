package br.com.fuelfinder.navigation.application.port.out;

import br.com.fuelfinder.navigation.application.model.StationDestination;

import java.util.Optional;
import java.util.UUID;

/**
 * Postos que podem ser destino de uma rota.
 */
public interface StationDestinations {

    /**
     * @return vazio se o posto nao existe ou esta inativo
     */
    Optional<StationDestination> findActive(UUID stationId);
}
