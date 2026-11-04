package br.com.fuelfinder.navigation.adapter.out.station;

import br.com.fuelfinder.navigation.application.model.StationDestination;
import br.com.fuelfinder.navigation.application.port.out.StationDestinations;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Destinos vindos do modulo de postos, pela sua porta de
 * entrada publica. E o unico ponto em que a navegacao
 * conhece o modulo station.
 */
public final class StationDestinationAdapter implements StationDestinations {

    private final QueryStationsUseCase stations;

    public StationDestinationAdapter(QueryStationsUseCase stations) {
        this.stations = Objects.requireNonNull(stations);
    }

    @Override
    public Optional<StationDestination> findActive(UUID stationId) {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        // includeInactive=false: posto inativo nao e destino.
        return stations.findById(StationId.from(stationId), false)
                .map(view -> {
                    Station station = view.station();

                    return new StationDestination(
                            station.getId().value(),
                            station.getName(),
                            station.getAddress().street(),
                            station.getAddress().city(),
                            station.getAddress().state(),
                            new Coordinate(
                                    station.getLocation().latitude(),
                                    station.getLocation().longitude()
                            ),
                            view.operatingStatus().name()
                    );
                });
    }
}
