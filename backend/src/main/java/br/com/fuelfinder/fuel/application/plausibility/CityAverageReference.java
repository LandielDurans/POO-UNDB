package br.com.fuelfinder.fuel.application.plausibility;

import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.application.port.out.PriceStatistics;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Media dos precos recentes dos outros postos ativos da
 * mesma cidade. Substitui a ANP enquanto a importacao
 * nao existe, para postos sem historico recente.
 */
public final class CityAverageReference implements PriceReference {

    private final FuelStations stations;
    private final PriceStatistics statistics;
    private final Duration window;
    private final Clock clock;

    public CityAverageReference(
            FuelStations stations,
            PriceStatistics statistics,
            Duration window,
            Clock clock
    ) {
        this.stations = Objects.requireNonNull(stations);
        this.statistics = Objects.requireNonNull(statistics);
        this.window = Objects.requireNonNull(window);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Optional<ReferencePrice> find(FuelStation station, FuelType fuel) {
        List<UUID> others = stations.activeInCity(station.city(), station.state()).stream()
                .filter(id -> !id.equals(station.id()))
                .toList();

        if (others.isEmpty()) {
            return Optional.empty();
        }

        return statistics.currentAverage(others, fuel, clock.instant().minus(window))
                .map(average -> new ReferencePrice(average, ReferenceSource.CITY_AVERAGE));
    }
}
