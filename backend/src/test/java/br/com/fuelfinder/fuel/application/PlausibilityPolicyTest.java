package br.com.fuelfinder.fuel.application;

import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.application.plausibility.CityAverageReference;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityCheck;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityPolicy;
import br.com.fuelfinder.fuel.application.plausibility.PriceReference;
import br.com.fuelfinder.fuel.application.plausibility.ReferencePrice;
import br.com.fuelfinder.fuel.application.plausibility.ReferenceSource;
import br.com.fuelfinder.fuel.application.plausibility.StationHistoryReference;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.application.port.out.PriceStatistics;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PlausibilityPolicyTest {

    private static final Instant NOW = Instant.parse("2026-11-05T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Duration WEEK = Duration.ofDays(7);
    private static final BigDecimal MAX = new BigDecimal("0.35");
    private static final FuelStation STATION = new FuelStation(UUID.randomUUID(), "Sao Luis", "MA");

    @Test
    void shouldAcceptExactlyThirtyFivePercentInBothDirections() {
        PlausibilityPolicy policy = policy(fixed("4.000", ReferenceSource.STATION_HISTORY));

        assertFalse(check(policy, "5.400").outOfRange());
        assertFalse(check(policy, "2.600").outOfRange());
        assertTrue(check(policy, "5.401").outOfRange());
        assertTrue(check(policy, "2.599").outOfRange());

        PlausibilityCheck above = check(policy, "5.401");
        assertEquals(new BigDecimal("35.03"), above.deviationPercent().orElseThrow());
        assertEquals(new BigDecimal("-35.03"), check(policy, "2.599").deviationPercent().orElseThrow());
    }

    @Test
    void shouldUseTheFirstAvailableReferenceInOrder() {
        PlausibilityPolicy policy = policy(
                (station, fuel) -> Optional.empty(),
                fixed("6.000", ReferenceSource.CITY_AVERAGE),
                fixed("1.000", ReferenceSource.STATION_HISTORY)
        );

        PlausibilityCheck result = check(policy, "6.500");

        assertEquals(ReferenceSource.CITY_AVERAGE, result.reference().source());
        assertFalse(result.outOfRange());
    }

    @Test
    void shouldPublishWithoutReferenceWhenThereIsNone() {
        PlausibilityCheck result = check(policy((station, fuel) -> Optional.empty()), "50.000");

        assertFalse(result.outOfRange());
        assertTrue(result.getReference().isEmpty());
        assertTrue(result.deviationPercent().isEmpty());
    }

    @Test
    void shouldAskStationHistoryForTheLastSevenDays() {
        PriceStatistics statistics = mock(PriceStatistics.class);
        when(statistics.stationAverage(STATION.id(), FuelType.DIESEL, NOW.minus(WEEK)))
                .thenReturn(Optional.of(new BigDecimal("6.12345")));

        ReferencePrice reference = new StationHistoryReference(statistics, WEEK, CLOCK)
                .find(STATION, FuelType.DIESEL)
                .orElseThrow();

        assertEquals(new BigDecimal("6.123"), reference.value());
        assertEquals(ReferenceSource.STATION_HISTORY, reference.source());
    }

    @Test
    void shouldAverageOnlyOtherStationsOfTheSameCity() {
        UUID neighbor = UUID.randomUUID();
        FuelStations stations = mock(FuelStations.class);
        PriceStatistics statistics = mock(PriceStatistics.class);

        when(stations.activeInCity("Sao Luis", "MA")).thenReturn(List.of(STATION.id(), neighbor));
        when(statistics.currentAverage(List.of(neighbor), FuelType.DIESEL, NOW.minus(WEEK)))
                .thenReturn(Optional.of(new BigDecimal("6.000")));

        CityAverageReference city = new CityAverageReference(stations, statistics, WEEK, CLOCK);

        assertEquals(ReferenceSource.CITY_AVERAGE, city.find(STATION, FuelType.DIESEL).orElseThrow().source());

        // Sozinho na cidade: sem referencia, sem consultar precos.
        when(stations.activeInCity("Sao Luis", "MA")).thenReturn(List.of(STATION.id()));
        reset(statistics);

        assertTrue(city.find(STATION, FuelType.DIESEL).isEmpty());
        verify(statistics, never()).currentAverage(any(), eq(FuelType.DIESEL), any());
    }

    private static PlausibilityCheck check(PlausibilityPolicy policy, String price) {
        return policy.check(STATION, FuelType.REGULAR_GASOLINE, PricePerLiter.of(price));
    }

    private static PlausibilityPolicy policy(PriceReference... references) {
        return new PlausibilityPolicy(List.of(references), MAX);
    }

    private static PriceReference fixed(String value, ReferenceSource source) {
        return (station, fuel) -> Optional.of(new ReferencePrice(new BigDecimal(value), source));
    }
}
