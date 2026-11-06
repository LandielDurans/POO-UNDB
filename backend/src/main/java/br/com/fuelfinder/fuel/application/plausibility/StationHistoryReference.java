package br.com.fuelfinder.fuel.application.plausibility;

import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.application.port.out.PriceStatistics;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Media recente do proprio posto (2.20: ultimos 7 dias).
 */
public final class StationHistoryReference implements PriceReference {

    private final PriceStatistics statistics;
    private final Duration window;
    private final Clock clock;

    public StationHistoryReference(PriceStatistics statistics, Duration window, Clock clock) {
        this.statistics = Objects.requireNonNull(statistics);
        this.window = Objects.requireNonNull(window);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Optional<ReferencePrice> find(FuelStation station, FuelType fuel) {
        return statistics.stationAverage(station.id(), fuel, clock.instant().minus(window))
                .map(average -> new ReferencePrice(average, ReferenceSource.STATION_HISTORY));
    }
}
