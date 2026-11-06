package br.com.fuelfinder.station.domain.model;

import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.enums.OperatingStatus;
import br.com.fuelfinder.station.domain.enums.StationStatus;
import br.com.fuelfinder.station.domain.exception.InvalidStationStateException;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class StationTest {

    private static final Instant NOW = Instant.parse("2026-11-03T12:00:00Z");

    @Test
    void shouldRegisterActiveStationWithNormalizedData() {
        Station station = station();

        assertEquals(StationStatus.ACTIVE, station.getStatus());
        assertEquals("Posto Litoraneo", station.getName());
        assertEquals("MA", station.getAddress().state());
        assertTrue(station.getBrand().isEmpty());
        assertEquals(0, station.getVersion());
    }

    @Test
    void shouldDeriveOperatingStatusFromHours() {
        Station station = station();

        assertEquals(OperatingStatus.OPEN, station.operatingStatusAt(LocalTime.NOON));
        assertEquals(OperatingStatus.CLOSED, station.operatingStatusAt(LocalTime.of(23, 0)));
    }

    @Test
    void shouldCloseTemporarilyAndReopen() {
        Station station = station();

        station.closeTemporarily("  Manutencao   das bombas ", NOW.plusSeconds(60));

        assertEquals(
                OperatingStatus.TEMPORARILY_CLOSED,
                station.operatingStatusAt(LocalTime.NOON)
        );
        assertEquals(
                "Manutencao das bombas",
                station.getTemporaryClosure().orElseThrow().reason()
        );
        assertThrows(
                InvalidStationStateException.class,
                () -> station.closeTemporarily("De novo", NOW.plusSeconds(61))
        );

        station.reopen(NOW.plusSeconds(120));

        assertTrue(station.getTemporaryClosure().isEmpty());
        assertEquals(OperatingStatus.OPEN, station.operatingStatusAt(LocalTime.NOON));
        assertThrows(
                InvalidStationStateException.class,
                () -> station.reopen(NOW.plusSeconds(121))
        );
    }

    @Test
    void shouldInactivateAndBlockFurtherChanges() {
        Station station = station();
        station.closeTemporarily("Reforma", NOW.plusSeconds(10));

        station.inactivate(InactivationReason.PERMANENTLY_CLOSED, null, NOW.plusSeconds(20));

        assertEquals(StationStatus.INACTIVE, station.getStatus());
        assertTrue(station.getTemporaryClosure().isEmpty());
        assertEquals(
                InactivationReason.PERMANENTLY_CLOSED,
                station.getInactivation().orElseThrow().reason()
        );

        assertThrows(
                InvalidStationStateException.class,
                () -> station.closeTemporarily("x", NOW.plusSeconds(30))
        );
        assertThrows(
                InvalidStationStateException.class,
                () -> station.inactivate(InactivationReason.OTHER, "x", NOW.plusSeconds(30))
        );
        assertThrows(
                InvalidStationStateException.class,
                () -> station.updateDetails(
                        "Outro", station.getCnpj(), null, station.getAddress(),
                        station.getLocation(), station.getOpeningHours(),
                        NOW.plusSeconds(30)
                )
        );
    }

    @Test
    void shouldRequireNoteForOtherReason() {
        Station station = station();

        assertThrows(
                IllegalArgumentException.class,
                () -> station.inactivate(InactivationReason.OTHER, "  ", NOW.plusSeconds(10))
        );
        assertEquals(StationStatus.ACTIVE, station.getStatus());
    }

    @Test
    void shouldRejectChangesDatedBeforeLastUpdate() {
        Station station = station();

        assertThrows(
                IllegalArgumentException.class,
                () -> station.closeTemporarily("Reforma", NOW.minusSeconds(1))
        );
    }

    @Test
    void shouldRejectInvalidRegistrationData() {
        assertThrows(IllegalArgumentException.class, () -> new StationAddress("Rua", "Cidade", "XX"));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(91, 0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0, Double.NaN));
        assertThrows(
                IllegalArgumentException.class,
                () -> Station.register(
                        StationId.newId(), "X", Cnpj.of("11222333000181"), null,
                        address(), new GeoPoint(-2.5, -44.3), hours(), NOW
                )
        );
    }

    static Station station() {
        return Station.register(
                StationId.newId(),
                "  Posto   Litoraneo ",
                Cnpj.of("11.222.333/0001-81"),
                " ",
                address(),
                new GeoPoint(-2.4945, -44.2470),
                hours(),
                NOW
        );
    }

    private static StationAddress address() {
        return new StationAddress("Av. Litoranea, 1000", "Sao Luis", "ma");
    }

    private static OpeningHours hours() {
        return OpeningHours.between(LocalTime.of(6, 0), LocalTime.of(22, 0));
    }
}
