package br.com.fuelfinder.station.application.port.in;

import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.UUID;

/**
 * Operacoes administrativas sobre postos. Toda
 * operacao registra o ator na auditoria do posto.
 */
public interface ManageStationsUseCase {

    StationId register(StationDetailsCommand details, UUID actorId);

    void update(StationId id, StationDetailsCommand details, UUID actorId);

    void closeTemporarily(StationId id, String reason, UUID actorId);

    void reopen(StationId id, UUID actorId);

    void inactivate(
            StationId id,
            InactivationReason reason,
            String note,
            UUID actorId
    );
}
