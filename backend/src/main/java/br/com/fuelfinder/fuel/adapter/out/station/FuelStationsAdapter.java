package br.com.fuelfinder.fuel.adapter.out.station;

import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.station.application.port.in.FindManagedStationUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Ponte para o modulo de postos, pelas portas de
 * entrada dele.
 */
public final class FuelStationsAdapter implements FuelStations {

    private final QueryStationsUseCase stations;
    private final FindManagedStationUseCase managed;

    public FuelStationsAdapter(QueryStationsUseCase stations, FindManagedStationUseCase managed) {
        this.stations = Objects.requireNonNull(stations);
        this.managed = Objects.requireNonNull(managed);
    }

    @Override
    public Optional<FuelStation> findActive(UUID stationId) {
        return stations.findById(StationId.from(stationId), false)
                .map(view -> new FuelStation(
                        stationId,
                        view.station().getAddress().city(),
                        view.station().getAddress().state()
                ));
    }

    @Override
    public List<UUID> activeInCity(String city, String state) {
        return stations.activeInCity(city, state).stream()
                .map(StationId::value)
                .toList();
    }

    @Override
    public UUID managedBy(UUID managerId) {
        return managed.stationOf(managerId).value();
    }
}
