package br.com.fuelfinder.favorite.adapter.out.station;

import br.com.fuelfinder.favorite.application.model.FavoriteStation;
import br.com.fuelfinder.favorite.application.port.out.FavoriteStations;
import br.com.fuelfinder.favorite.domain.model.Favorite;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class FavoriteStationsAdapter implements FavoriteStations {

    private final QueryStationsUseCase stations;

    public FavoriteStationsAdapter(QueryStationsUseCase stations) {
        this.stations = Objects.requireNonNull(stations);
    }

    @Override
    public boolean isActive(UUID stationId) {
        return stations.findById(StationId.from(stationId), false).isPresent();
    }

    @Override
    public Optional<FavoriteStation> describe(Favorite favorite) {
        return stations.findById(StationId.from(favorite.stationId()), false)
                .map(view -> {
                    Station station = view.station();

                    return new FavoriteStation(
                            favorite.stationId(),
                            station.getName(),
                            station.getBrand().orElse(null),
                            station.getAddress().street(),
                            station.getAddress().city(),
                            station.getAddress().state(),
                            station.getLocation().latitude(),
                            station.getLocation().longitude(),
                            view.operatingStatus().name(),
                            favorite.addedAt()
                    );
                });
    }
}
