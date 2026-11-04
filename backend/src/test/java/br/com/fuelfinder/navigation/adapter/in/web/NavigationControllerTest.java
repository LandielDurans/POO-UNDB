package br.com.fuelfinder.navigation.adapter.in.web;

import br.com.fuelfinder.identity.adapter.in.web.RegistrationHttpExceptionHandler;
import br.com.fuelfinder.identity.adapter.in.web.WebSecurityTestConfiguration;
import br.com.fuelfinder.navigation.adapter.in.web.dto.RouteRequest;
import br.com.fuelfinder.navigation.adapter.in.web.dto.RouteResponse;
import br.com.fuelfinder.navigation.application.exception.DestinationNotFoundException;
import br.com.fuelfinder.navigation.application.exception.RouteCalculationFailedException;
import br.com.fuelfinder.navigation.application.exception.RouteFailure;
import br.com.fuelfinder.navigation.application.model.ExternalNavigationLinks;
import br.com.fuelfinder.navigation.application.model.RouteToStation;
import br.com.fuelfinder.navigation.application.model.StationDestination;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteCommand;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteUseCase;
import br.com.fuelfinder.navigation.domain.enums.Maneuver;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.model.RouteInstruction;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NavigationController.class)
@Import({
        NavigationHttpExceptionHandler.class,
        RegistrationHttpExceptionHandler.class,
        WebSecurityTestConfiguration.class
})
@ActiveProfiles("test")
class NavigationControllerTest {

    private static final String URL = "/api/v1/navigation/routes";
    private static final UUID STATION_ID = UUID.fromString("6f1c2b9e-0000-4000-8000-000000000001");
    private static final Coordinate STATION = new Coordinate(-2.4945, -44.247);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PlanRouteUseCase planRoute;

    @Test
    void shouldRequireAuthentication() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body(-2.5307, -44.3068)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        verifyNoInteractions(planRoute);
    }

    @Test
    void shouldReturnRouteWithoutCaching() throws Exception {
        when(planRoute.plan(any())).thenReturn(result());

        request(body(-2.5307, -44.3068))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.station.id").value(STATION_ID.toString()))
                .andExpect(jsonPath("$.station.operatingStatus").value("OPEN"))
                .andExpect(jsonPath("$.distanceMeters").value(1251))
                .andExpect(jsonPath("$.durationSeconds").value(90))
                .andExpect(jsonPath("$.geometry.type").value("LineString"))
                // GeoJSON: [longitude, latitude].
                .andExpect(jsonPath("$.geometry.coordinates[0][0]").value(-44.2993))
                .andExpect(jsonPath("$.geometry.coordinates[0][1]").value(-2.53))
                .andExpect(jsonPath("$.bbox[0]").value(-44.2993))
                .andExpect(jsonPath("$.instructions[0].maneuver").value("TURN_LEFT"))
                .andExpect(jsonPath("$.instructions[0].pointRange[1]").value(1))
                .andExpect(jsonPath("$.instructions[1].maneuver").value("ARRIVE"))
                .andExpect(jsonPath("$.externalLinks.waze").value(containsString("-2.494500%2C-44.247000")))
                .andExpect(jsonPath("$.attribution.url").value("https://www.openstreetmap.org/copyright"))
                .andExpect(jsonPath("$.attribution.copyrights[1]").value("OpenStreetMap contributors"))
                .andExpect(jsonPath("$.calculatedAt").value("2026-11-04T12:00:00Z"));

        ArgumentCaptor<PlanRouteCommand> command = ArgumentCaptor.forClass(PlanRouteCommand.class);
        verify(planRoute).plan(command.capture());
        assertEquals(STATION_ID, command.getValue().stationId());
        assertEquals(new Coordinate(-2.5307, -44.3068), command.getValue().origin());
    }

    @Test
    void shouldValidateRequest() throws Exception {
        request(body(95, -44.3068)).andExpect(status().isBadRequest());
        request(body(-2.5307, -200)).andExpect(status().isBadRequest());
        request("{\"stationId\": \"" + STATION_ID + "\"}").andExpect(status().isBadRequest());
        request("{\"stationId\": \"nao-e-uuid\", \"origin\": {\"latitude\": 1, \"longitude\": 1}}")
                .andExpect(status().isBadRequest());
        request("{nao e json").andExpect(status().isBadRequest());

        verifyNoInteractions(planRoute);
    }

    @Test
    void shouldKeepPositionsOutOfToString() {
        // O Spring registra corpos em DEBUG/TRACE pelo toString().
        RouteRequest request = new RouteRequest(
                STATION_ID,
                new RouteRequest.Origin(-2.529877, -44.299277)
        );

        for (String text : List.of(request.toString(), request.origin().toString())) {
            assertFalse(text.contains("2.529877"), text);
            assertFalse(text.contains("44.299277"), text);
        }

        // O tracado comeca perto da origem: -2.53, -44.2993.
        String response = RouteResponse.of(result()).toString();

        assertFalse(response.contains("44.2993"), response);
        assertFalse(response.contains("Rua X"), response);
    }

    @Test
    void shouldReturn404ForUnknownStation() throws Exception {
        when(planRoute.plan(any())).thenThrow(new DestinationNotFoundException());

        request(body(-2.5307, -44.3068))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
    }

    @Test
    void shouldMapRoutingFailuresWithFallbackLinks() throws Exception {
        expectFailure(RouteFailure.ORIGIN_NOT_ROUTABLE, 422, "ORIGIN_NOT_ROUTABLE");
        expectFailure(RouteFailure.DESTINATION_NOT_ROUTABLE, 422, "DESTINATION_NOT_ROUTABLE");
        expectFailure(RouteFailure.NO_ROUTE, 422, "ROUTE_NOT_FOUND");
        expectFailure(RouteFailure.ENGINE_TIMEOUT, 504, "ROUTING_TIMEOUT");

        expectFailure(RouteFailure.ENGINE_UNAVAILABLE, 503, "ROUTING_UNAVAILABLE")
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "30"));
    }

    @Test
    void shouldNotEchoTheOriginInErrors() throws Exception {
        when(planRoute.plan(any())).thenThrow(new RouteCalculationFailedException(
                RouteFailure.ORIGIN_NOT_ROUTABLE,
                ExternalNavigationLinks.forDestination(STATION)
        ));

        String response = request(body(-9.123457, -39.123457))
                .andReturn().getResponse().getContentAsString();

        assertFalse(response.contains("9.123457"));
        assertFalse(response.contains("39.123457"));
    }

    private ResultActions expectFailure(RouteFailure failure, int status, String code) throws Exception {
        reset(planRoute);
        when(planRoute.plan(any())).thenThrow(new RouteCalculationFailedException(
                failure,
                ExternalNavigationLinks.forDestination(STATION)
        ));

        return request(body(-2.5307, -44.3068))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.externalLinks.googleMaps").value(containsString("destination=-2.494500")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    private ResultActions request(String body) throws Exception {
        return mvc.perform(post(URL)
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String body(double latitude, double longitude) {
        return """
                {"stationId": "%s", "origin": {"latitude": %s, "longitude": %s}}
                """.formatted(STATION_ID, latitude, longitude);
    }

    private static RouteToStation result() {
        Route route = new Route(
                1250.6,
                Duration.ofMillis(90102),
                List.of(new Coordinate(-2.53, -44.2993), STATION),
                List.of(
                        new RouteInstruction("Vire à esquerda na Rua X", "Rua X", Maneuver.TURN_LEFT,
                                1250.6, Duration.ofMillis(90102), 0, 1, null),
                        new RouteInstruction("Destino alcançado!", "", Maneuver.ARRIVE,
                                0, Duration.ZERO, 1, 1, null)
                ),
                List.of("GraphHopper", "OpenStreetMap contributors"),
                "2026-11-03T00:32:34Z"
        );

        return new RouteToStation(
                new StationDestination(STATION_ID, "Posto Litoraneo", "Av. Litoranea, 1000",
                        "Sao Luis", "MA", STATION, "OPEN"),
                route,
                ExternalNavigationLinks.forDestination(STATION),
                Instant.parse("2026-11-04T12:00:00Z")
        );
    }
}
