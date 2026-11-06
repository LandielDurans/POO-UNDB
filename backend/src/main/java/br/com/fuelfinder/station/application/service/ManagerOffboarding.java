package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Instant;
import java.util.UUID;

/**
 * Encerra o vinculo do gerente quando o posto e
 * inativado, na mesma transacao da inativacao.
 */
public interface ManagerOffboarding {

    ManagerOffboarding NONE = (stationId, actorId, at) -> {
    };

    void stationInactivated(StationId stationId, UUID actorId, Instant at);
}
