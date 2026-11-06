package br.com.fuelfinder.station.application.port.out;

import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.domain.model.ManagerAssignment;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.Optional;
import java.util.UUID;

public interface ManagerAssignmentRepository {

    Optional<ManagerAssignment> findActiveByStation(StationId stationId);

    Optional<ManagerAssignment> findActiveByUser(UUID userId);

    /**
     * @throws br.com.fuelfinder.station.application.exception.UserAlreadyManagesStationException
     *         se a conta ja tiver vinculo ativo
     * @throws br.com.fuelfinder.station.application.exception.StationConcurrentModificationException
     *         se o posto ganhar outro gerente ao mesmo tempo
     */
    void insert(ManagerAssignment assignment);

    /**
     * Grava o encerramento de um vinculo ativo.
     *
     * @throws br.com.fuelfinder.station.application.exception.StationConcurrentModificationException
     *         se o vinculo ja tiver sido encerrado
     */
    void end(ManagerAssignment assignment);

    void audit(StationAuditEntry entry);
}
