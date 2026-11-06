package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.port.in.QueryStationAuditUseCase;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.List;
import java.util.Objects;

public final class StationAuditQueryService implements QueryStationAuditUseCase {

    private final StationRepository repository;

    public StationAuditQueryService(StationRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public List<StationAuditEntry> audit(StationId stationId, int page, int size) {
        Objects.requireNonNull(stationId, "Id do posto nao pode ser nulo.");
        Paging.validate(page, size, MAX_PAGE_SIZE);

        return repository.findAudit(stationId, page * size, size);
    }
}
