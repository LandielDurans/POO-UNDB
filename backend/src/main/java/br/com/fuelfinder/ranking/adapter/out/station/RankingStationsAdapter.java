package br.com.fuelfinder.ranking.adapter.out.station;

import br.com.fuelfinder.ranking.application.model.NearbyCandidate;
import br.com.fuelfinder.ranking.application.model.StationSummary;
import br.com.fuelfinder.ranking.application.port.out.RankingStations;
import br.com.fuelfinder.station.application.model.NearbyStation;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.enums.OperatingStatus;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;

import java.util.List;
import java.util.Objects;

/**
 * Ponte para a busca por proximidade do modulo de
 * postos, que ja valida posicao, raio e limite.
 */
public final class RankingStationsAdapter implements RankingStations {

    private final QueryStationsUseCase stations;

    public RankingStationsAdapter(QueryStationsUseCase stations) {
        this.stations = Objects.requireNonNull(stations);
    }

    @Override
    public List<NearbyCandidate> nearby(double latitude, double longitude, double radiusMeters, int limit) {
        return stations.nearby(new GeoPoint(latitude, longitude), radiusMeters, limit).stream()
                .map(RankingStationsAdapter::candidate)
                .toList();
    }

    private static NearbyCandidate candidate(NearbyStation nearby) {
        Station station = nearby.view().station();
        OperatingStatus status = nearby.view().operatingStatus();

        return new NearbyCandidate(
                new StationSummary(
                        station.getId().value(),
                        station.getName(),
                        station.getBrand().orElse(null),
                        station.getAddress().street(),
                        station.getAddress().city(),
                        station.getAddress().state(),
                        station.getLocation().latitude(),
                        station.getLocation().longitude(),
                        status.name(),
                        status == OperatingStatus.TEMPORARILY_CLOSED
                ),
                nearby.distanceMeters()
        );
    }
}
