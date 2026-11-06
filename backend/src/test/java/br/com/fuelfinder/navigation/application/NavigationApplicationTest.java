package br.com.fuelfinder.navigation.application;

import br.com.fuelfinder.navigation.adapter.out.station.StationDestinationAdapter;
import br.com.fuelfinder.navigation.application.exception.DestinationNotFoundException;
import br.com.fuelfinder.navigation.application.exception.RouteCalculationFailedException;
import br.com.fuelfinder.navigation.application.exception.RouteFailure;
import br.com.fuelfinder.navigation.application.exception.RoutingEngineException;
import br.com.fuelfinder.navigation.application.model.ExternalNavigationLinks;
import br.com.fuelfinder.navigation.application.model.RouteToStation;
import br.com.fuelfinder.navigation.application.model.StationDestination;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteCommand;
import br.com.fuelfinder.navigation.application.port.out.RoutingEngine;
import br.com.fuelfinder.navigation.application.port.out.StationDestinations;
import br.com.fuelfinder.navigation.application.service.RoutePlanningService;
import br.com.fuelfinder.navigation.domain.enums.Maneuver;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.model.RouteInstruction;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;
import br.com.fuelfinder.station.application.model.StationView;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.enums.OperatingStatus;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NavigationApplicationTest {

    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");
    private static final Coordinate ORIGIN = new Coordinate(-2.529877, -44.299277);
    private static final Coordinate STATION = new Coordinate(-2.4945, -44.247);

    private final StationDestinations destinations = mock(StationDestinations.class);
    private final RoutingEngine engine = mock(RoutingEngine.class);

    private final RoutePlanningService service = new RoutePlanningService(
            destinations, engine, Clock.fixed(NOW, ZoneOffset.UTC)
    );

    private final UUID stationId = UUID.randomUUID();

    @Test
    void shouldBuildExternalLinksFromDestinationOnly() {
        ExternalNavigationLinks links = ExternalNavigationLinks.forDestination(STATION);

        assertEquals(
                "https://www.google.com/maps/dir/?api=1&destination=-2.494500%2C-44.247000"
                        + "&travelmode=driving&dir_action=navigate",
                links.googleMaps().toString()
        );
        assertEquals(
                "https://waze.com/ul?ll=-2.494500%2C-44.247000&navigate=yes",
                links.waze().toString()
        );
    }

    @Test
    void shouldFormatLinksWithDotsEvenUnderBrazilianLocale() {
        Locale previous = Locale.getDefault();

        try {
            Locale.setDefault(Locale.of("pt", "BR"));

            String waze = ExternalNavigationLinks.forDestination(STATION).waze().toString();

            assertTrue(waze.contains("-2.494500%2C-44.247000"), waze);
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void shouldPlanRouteToActiveStation() {
        givenStation();
        Route route = route();
        when(engine.route(ORIGIN, STATION)).thenReturn(route);

        RouteToStation result = service.plan(new PlanRouteCommand(stationId, ORIGIN));

        assertEquals(route, result.route());
        assertEquals(NOW, result.calculatedAt());
        assertEquals(ExternalNavigationLinks.forDestination(STATION), result.externalLinks());
        assertEquals("OPEN", result.destination().operatingStatus());
    }

    @Test
    void shouldNotCallEngineForUnknownStation() {
        when(destinations.findActive(stationId)).thenReturn(Optional.empty());

        assertThrows(
                DestinationNotFoundException.class,
                () -> service.plan(new PlanRouteCommand(stationId, ORIGIN))
        );

        // A posicao do usuario nao sai do backend.
        verifyNoInteractions(engine);
    }

    @Test
    void shouldKeepFallbackLinksOnEveryRoutingFailure() {
        givenStation();

        for (RouteFailure failure : RouteFailure.values()) {
            when(engine.route(any(), any()))
                    .thenThrow(new RoutingEngineException(failure, "teste"));

            RouteCalculationFailedException exception = assertThrows(
                    RouteCalculationFailedException.class,
                    () -> service.plan(new PlanRouteCommand(stationId, ORIGIN))
            );

            assertEquals(failure, exception.failure());
            assertEquals(
                    ExternalNavigationLinks.forDestination(STATION),
                    exception.fallbackLinks()
            );
            reset(engine);
        }
    }

    @Test
    void shouldRedactCommand() {
        String text = new PlanRouteCommand(stationId, ORIGIN).toString();

        assertFalse(text.contains("2.529877"));
        assertFalse(text.contains("44.299277"));
    }

    @Test
    void shouldLookUpOnlyActiveStations() {
        QueryStationsUseCase stations = mock(QueryStationsUseCase.class);
        Station station = Station.register(
                StationId.newId(), "Posto Litoraneo", Cnpj.of("11222333000181"), null,
                new StationAddress("Av. Litoranea, 1000", "Sao Luis", "MA"),
                new GeoPoint(-2.4945, -44.247),
                OpeningHours.twentyFourHours(),
                NOW
        );
        when(stations.findById(station.getId(), false))
                .thenReturn(Optional.of(new StationView(station, OperatingStatus.TEMPORARILY_CLOSED)));

        StationDestination destination = new StationDestinationAdapter(stations)
                .findActive(station.getId().value())
                .orElseThrow();

        assertEquals("Posto Litoraneo", destination.name());
        assertEquals(new Coordinate(-2.4945, -44.247), destination.location());
        assertEquals("TEMPORARILY_CLOSED", destination.operatingStatus());
        assertEquals("Sao Luis", destination.city());
        verify(stations).findById(station.getId(), false);
    }

    private void givenStation() {
        when(destinations.findActive(stationId)).thenReturn(Optional.of(new StationDestination(
                stationId, "Posto Litoraneo", "Av. Litoranea, 1000", "Sao Luis", "MA", STATION, "OPEN"
        )));
    }

    private static Route route() {
        return new Route(
                1000,
                Duration.ofSeconds(120),
                List.of(new Coordinate(-2.53, -44.30), STATION),
                List.of(new RouteInstruction(
                        "Destino alcançado!", "", Maneuver.ARRIVE, 0, Duration.ZERO, 1, 1, null
                )),
                List.of("GraphHopper", "OpenStreetMap contributors"),
                "2026-11-03T00:32:34Z"
        );
    }
}
