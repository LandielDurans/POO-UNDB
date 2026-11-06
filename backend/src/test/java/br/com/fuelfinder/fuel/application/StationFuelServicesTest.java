package br.com.fuelfinder.fuel.application;

import br.com.fuelfinder.fuel.application.exception.FuelNotOfferedException;
import br.com.fuelfinder.fuel.application.exception.FuelStationNotFoundException;
import br.com.fuelfinder.fuel.application.exception.FuelUnavailableException;
import br.com.fuelfinder.fuel.application.exception.PriceOutOfRangeException;
import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.application.model.FuelEstimate;
import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.application.model.PriceChange;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityPolicy;
import br.com.fuelfinder.fuel.application.plausibility.ReferencePrice;
import br.com.fuelfinder.fuel.application.plausibility.ReferenceSource;
import br.com.fuelfinder.fuel.application.port.in.PublishPriceCommand;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.application.port.out.StationFuelRepository;
import br.com.fuelfinder.fuel.application.service.StationFuelQueryService;
import br.com.fuelfinder.fuel.application.service.StationFuelService;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.enums.OperationalReason;
import br.com.fuelfinder.fuel.domain.model.StationFuel;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

class StationFuelServicesTest {

    private static final Instant NOW = Instant.parse("2026-11-05T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Duration STALE_AFTER = Duration.ofDays(15);
    private static final UUID STATION_ID = UUID.randomUUID();
    private static final UUID MANAGER = UUID.randomUUID();
    private static final FuelStation STATION = new FuelStation(STATION_ID, "Sao Luis", "MA");

    private StationFuelRepository repository;
    private FuelStations stations;
    private StationFuelService service;
    private StationFuelQueryService query;

    @BeforeEach
    void setUp() {
        repository = mock(StationFuelRepository.class);
        stations = mock(FuelStations.class);
        when(stations.findActive(STATION_ID)).thenReturn(Optional.of(STATION));

        // Referencia fixa de R$ 6,00.
        PlausibilityPolicy policy = new PlausibilityPolicy(
                List.of((station, fuel) -> Optional.of(
                        new ReferencePrice(new BigDecimal("6.000"), ReferenceSource.STATION_HISTORY)
                )),
                new BigDecimal("0.35")
        );

        service = new StationFuelService(repository, stations, policy, STALE_AFTER, CLOCK);
        query = new StationFuelQueryService(repository, stations, STALE_AFTER, CLOCK);
    }

    @Test
    void shouldPublishFirstPriceWithHistoryAndReference() {
        service.publishPrice(command("6.199", false, OperationalReason.PENDING_OPERATIONAL_UPDATE));

        ArgumentCaptor<PriceChange> change = ArgumentCaptor.forClass(PriceChange.class);
        verify(repository).savePrice(any(StationFuel.class), change.capture(), isNull());

        assertNull(change.getValue().previousPrice());
        assertEquals(PricePerLiter.of("6.199"), change.getValue().newPrice());
        assertEquals(MANAGER, change.getValue().changedBy());
        assertEquals(NOW, change.getValue().changedAt());
        assertFalse(change.getValue().outlierConfirmed());
        assertEquals(new BigDecimal("6.000"), change.getValue().reference().value());
        assertEquals(OperationalReason.PENDING_OPERATIONAL_UPDATE, change.getValue().justification().reason());
    }

    @Test
    void shouldRecordPreviousPriceOnUpdate() {
        when(repository.find(STATION_ID, FuelType.DIESEL)).thenReturn(Optional.of(offered("5.900")));

        service.publishPrice(command("6.100", false, null));

        ArgumentCaptor<PriceChange> change = ArgumentCaptor.forClass(PriceChange.class);
        verify(repository).savePrice(any(StationFuel.class), change.capture(), isNull());
        assertEquals(PricePerLiter.of("5.900"), change.getValue().previousPrice());
    }

    @Test
    void shouldRefuseOutlierUntilConfirmedAndAuditBoth() {
        PriceOutOfRangeException refused = assertThrows(
                PriceOutOfRangeException.class,
                () -> service.publishPrice(command("9.000", false, null))
        );

        assertEquals(new BigDecimal("50.00"), refused.check().deviationPercent().orElseThrow());
        verify(repository, never()).savePrice(any(), any(), any());

        ArgumentCaptor<FuelAuditEntry> flagged = ArgumentCaptor.forClass(FuelAuditEntry.class);
        verify(repository).audit(flagged.capture());
        assertEquals(FuelAuditEntry.Action.OUTLIER_FLAGGED, flagged.getValue().action());
        assertTrue(flagged.getValue().details().contains("referencia=6.000 (STATION_HISTORY)"));

        service.publishPrice(command("9.000", true, null));

        ArgumentCaptor<PriceChange> change = ArgumentCaptor.forClass(PriceChange.class);
        ArgumentCaptor<FuelAuditEntry> confirmed = ArgumentCaptor.forClass(FuelAuditEntry.class);
        verify(repository).savePrice(any(StationFuel.class), change.capture(), confirmed.capture());

        assertTrue(change.getValue().outlierConfirmed());
        assertEquals(FuelAuditEntry.Action.OUTLIER_CONFIRMED, confirmed.getValue().action());
    }

    @Test
    void shouldRejectPricesForInactiveStations() {
        when(stations.findActive(STATION_ID)).thenReturn(Optional.empty());

        assertThrows(FuelStationNotFoundException.class, () -> service.publishPrice(command("6.000", false, null)));
        assertThrows(FuelStationNotFoundException.class, () -> query.menu(STATION_ID));
        verifyNoInteractions(repository);
    }

    @Test
    void shouldAuditAvailabilityChanges() {
        when(repository.find(STATION_ID, FuelType.DIESEL)).thenReturn(Optional.of(offered("5.900")));

        service.markUnavailable(
                STATION_ID,
                FuelType.DIESEL,
                Justification.of(OperationalReason.OTHER, "Tanque em limpeza"),
                MANAGER
        );

        ArgumentCaptor<FuelAuditEntry> audit = ArgumentCaptor.forClass(FuelAuditEntry.class);
        verify(repository).saveAvailability(any(StationFuel.class), audit.capture());
        assertEquals(FuelAuditEntry.Action.MARKED_UNAVAILABLE, audit.getValue().action());
        assertEquals("OTHER: Tanque em limpeza", audit.getValue().details());

        when(repository.find(STATION_ID, FuelType.ETHANOL)).thenReturn(Optional.empty());
        assertThrows(FuelNotOfferedException.class,
                () -> service.reactivate(STATION_ID, FuelType.ETHANOL, MANAGER));
    }

    @Test
    void shouldEstimateLitersRoundedDown() {
        when(repository.find(STATION_ID, FuelType.REGULAR_GASOLINE))
                .thenReturn(Optional.of(fuel(FuelType.REGULAR_GASOLINE, "5.800", NOW)));

        FuelEstimate estimate = query.estimate(STATION_ID, FuelType.REGULAR_GASOLINE, new BigDecimal("100"));

        // 100 / 5,80 = 17,2413... (2.30).
        assertEquals(new BigDecimal("17.24"), estimate.liters());
        assertEquals(new BigDecimal("100.00"), estimate.amount());
        assertFalse(estimate.fuel().stale());

        assertThrows(IllegalArgumentException.class,
                () -> query.estimate(STATION_ID, FuelType.REGULAR_GASOLINE, new BigDecimal("0.99")));
        assertThrows(IllegalArgumentException.class,
                () -> query.estimate(STATION_ID, FuelType.REGULAR_GASOLINE, new BigDecimal("10000.01")));
        assertThrows(IllegalArgumentException.class,
                () -> query.estimate(STATION_ID, FuelType.REGULAR_GASOLINE, new BigDecimal("50.001")));
    }

    @Test
    void shouldEstimateWithStalePriceButNotWithUnavailableFuel() {
        StationFuel stale = fuel(FuelType.REGULAR_GASOLINE, "5.800", NOW.minus(STALE_AFTER));
        when(repository.find(STATION_ID, FuelType.REGULAR_GASOLINE)).thenReturn(Optional.of(stale));

        assertTrue(query.estimate(STATION_ID, FuelType.REGULAR_GASOLINE, BigDecimal.TEN).fuel().stale());

        stale.markUnavailable(Justification.of(OperationalReason.MAINTENANCE, null), NOW);

        assertThrows(FuelUnavailableException.class,
                () -> query.estimate(STATION_ID, FuelType.REGULAR_GASOLINE, BigDecimal.TEN));
    }

    @Test
    void shouldListMenuInFuelOrderAndLimitHistoryPeriod() {
        when(repository.findAll(STATION_ID)).thenReturn(List.of(
                fuel(FuelType.ETHANOL, "4.500", NOW),
                fuel(FuelType.REGULAR_GASOLINE, "5.800", NOW)
        ));

        assertEquals(
                List.of(FuelType.REGULAR_GASOLINE, FuelType.ETHANOL),
                query.menu(STATION_ID).stream().map(view -> view.fuel().getFuel()).toList()
        );

        query.history(STATION_ID, FuelType.ETHANOL, 30);
        verify(repository).history(STATION_ID, FuelType.ETHANOL, NOW.minus(Duration.ofDays(30)));

        assertThrows(IllegalArgumentException.class, () -> query.history(STATION_ID, FuelType.ETHANOL, 0));
        assertThrows(IllegalArgumentException.class, () -> query.history(STATION_ID, FuelType.ETHANOL, 366));
    }

    private static PublishPriceCommand command(String price, boolean confirm, OperationalReason justification) {
        return new PublishPriceCommand(
                STATION_ID,
                FuelType.DIESEL,
                new BigDecimal(price),
                confirm,
                justification,
                null,
                MANAGER
        );
    }

    private static StationFuel offered(String price) {
        return fuel(FuelType.DIESEL, price, NOW.minus(Duration.ofDays(1)));
    }

    private static StationFuel fuel(FuelType type, String price, Instant updatedAt) {
        return StationFuel.offer(STATION_ID, type, PricePerLiter.of(price), updatedAt);
    }
}
