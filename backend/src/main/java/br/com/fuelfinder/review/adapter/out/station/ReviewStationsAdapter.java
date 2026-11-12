package br.com.fuelfinder.review.adapter.out.station;

import br.com.fuelfinder.review.application.port.out.ReviewStations;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.Objects;
import java.util.UUID;

public final class ReviewStationsAdapter implements ReviewStations {

    private final QueryStationsUseCase stations;

    public ReviewStationsAdapter(QueryStationsUseCase stations) {
        this.stations = Objects.requireNonNull(stations);
    }

    @Override
    public boolean isActive(UUID stationId) {
        return stations.findById(StationId.from(stationId), false).isPresent();
    }
}
