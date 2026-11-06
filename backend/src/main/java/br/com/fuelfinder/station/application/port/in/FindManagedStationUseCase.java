package br.com.fuelfinder.station.application.port.in;

import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.UUID;

/**
 * Posto sob responsabilidade de um gerente. As rotas do
 * gerente nunca recebem o id do posto: ele vem daqui.
 */
public interface FindManagedStationUseCase {

    /**
     * @throws br.com.fuelfinder.station.application.exception.NotAStationManagerException
     */
    StationId stationOf(UUID managerId);
}
