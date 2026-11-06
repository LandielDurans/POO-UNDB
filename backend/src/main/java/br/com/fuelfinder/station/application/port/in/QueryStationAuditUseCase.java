package br.com.fuelfinder.station.application.port.in;

import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.List;

/**
 * Trilha de auditoria de um posto (2.55), da mais
 * recente para a mais antiga.
 */
public interface QueryStationAuditUseCase {

    int MAX_PAGE_SIZE = 100;

    List<StationAuditEntry> audit(StationId stationId, int page, int size);
}
