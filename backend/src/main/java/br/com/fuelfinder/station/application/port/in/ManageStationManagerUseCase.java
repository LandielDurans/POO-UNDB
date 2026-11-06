package br.com.fuelfinder.station.application.port.in;

import br.com.fuelfinder.station.application.model.StationManagerView;
import br.com.fuelfinder.station.domain.enums.ManagerEndReason;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.Optional;
import java.util.UUID;

/**
 * Vinculo de gerentes pelo ADMIN (2.6 a 2.8). No MVP o
 * ADMIN vincula direto, sem solicitacao do gerente.
 */
public interface ManageStationManagerUseCase {

    /**
     * Vincula a conta do e-mail como gerente do posto.
     * Se o posto ja tiver gerente, substitui: o antigo
     * perde o papel e as sessoes na mesma operacao, e
     * reason passa a ser obrigatorio.
     */
    void assign(
            StationId stationId,
            String email,
            ManagerEndReason reason,
            String note,
            UUID actorId
    );

    void remove(
            StationId stationId,
            ManagerEndReason reason,
            String note,
            UUID actorId
    );

    Optional<StationManagerView> currentManager(StationId stationId);
}
