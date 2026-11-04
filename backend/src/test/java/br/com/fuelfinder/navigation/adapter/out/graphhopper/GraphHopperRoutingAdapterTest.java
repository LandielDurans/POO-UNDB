package br.com.fuelfinder.navigation.adapter.out.graphhopper;

import br.com.fuelfinder.navigation.adapter.out.graphhopper.dto.GhRouteRequest;
import br.com.fuelfinder.navigation.application.exception.RouteFailure;
import br.com.fuelfinder.navigation.application.exception.RoutingEngineException;
import br.com.fuelfinder.navigation.domain.enums.Maneuver;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.model.RouteInstruction;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GraphHopperRoutingAdapterTest {

    private static final String BASE_URL = "http://graphhopper.test";

    // Coordenadas inventadas, faceis de procurar em mensagens.
    private static final Coordinate ORIGIN = new Coordinate(-2.529877, -44.299277);
    private static final Coordinate STATION = new Coordinate(-2.524011, -44.294011);

    private static final String ROUTE_OK = """
            {"hints": {"visited_nodes.sum": 12},
             "info": {"copyrights": ["GraphHopper", "OpenStreetMap contributors"], "took": 3,
                      "road_data_timestamp": "2026-11-03T00:32:34Z"},
             "paths": [{
               "distance": 1250.613, "weight": 98.1, "time": 90102, "transfers": 0,
               "points_encoded": false, "bbox": [-44.2993, -2.53, -44.294, -2.524],
               "points": {"type": "LineString", "coordinates": [
                 [-44.2993, -2.53], [-44.294, -2.53], [-44.294, -2.524]]},
               "instructions": [
                 {"distance": 587.1, "heading": 89.9, "sign": 0, "interval": [0, 1],
                  "text": "Continue na Avenida Fixture Sul", "time": 35226,
                  "street_name": "Avenida Fixture Sul"},
                 {"distance": 663.5, "sign": -2, "interval": [1, 2],
                  "text": "Vire à esquerda na Avenida Fixture Leste", "time": 54876,
                  "street_name": "Avenida Fixture Leste"},
                 {"exit_number": 3, "distance": 0.0, "sign": 6, "exited": true, "interval": [2, 2],
                  "text": "Na rotatória, saia na 3 saida", "time": 0, "street_name": ""},
                 {"distance": 0.0, "sign": 4, "last_heading": 1.2, "interval": [2, 2],
                  "text": "Destino alcançado!", "time": 0, "street_name": ""}],
               "details": {}, "ascend": 0.0, "descend": 0.0,
               "snapped_waypoints": {"type": "LineString",
                                     "coordinates": [[-44.2993, -2.53], [-44.294, -2.524]]}}]}
            """;

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private GraphHopperRoutingAdapter adapter;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new GraphHopperRoutingAdapter(builder.build(), "car", "pt_BR", 8);
    }

    @Test
    void shouldSendOnlyTheWhitelistedFieldsWithLonLatOrder() {
        server.expect(once(), requestTo(BASE_URL + "/route"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                // STRICT: nenhum campo a mais (custom_model, ch.disable...).
                .andExpect(content().json("""
                        {"points": [[-44.299277, -2.529877], [-44.294011, -2.524011]],
                         "profile": "car", "locale": "pt_BR", "instructions": true,
                         "calc_points": true, "points_encoded": false}
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess(ROUTE_OK, MediaType.APPLICATION_JSON));

        adapter.route(ORIGIN, STATION);

        server.verify();
    }

    @Test
    void shouldMapRouteResponse() {
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withSuccess(ROUTE_OK, MediaType.APPLICATION_JSON));

        Route route = adapter.route(ORIGIN, STATION);

        assertEquals(1250.613, route.distanceMeters());
        assertEquals(Duration.ofMillis(90102), route.duration());
        assertEquals(new Coordinate(-2.53, -44.2993), route.geometry().getFirst());
        assertEquals(List.of("GraphHopper", "OpenStreetMap contributors"), route.dataCopyrights());
        assertEquals("2026-11-03T00:32:34Z", route.mapDataTimestamp());

        List<RouteInstruction> instructions = route.instructions();
        assertEquals(
                List.of(Maneuver.CONTINUE, Maneuver.TURN_LEFT, Maneuver.ENTER_ROUNDABOUT, Maneuver.ARRIVE),
                instructions.stream().map(RouteInstruction::maneuver).toList()
        );
        assertEquals("Vire à esquerda na Avenida Fixture Leste", instructions.get(1).text());
        assertEquals("Avenida Fixture Leste", instructions.get(1).streetName());
        assertEquals(1, instructions.get(1).fromPoint());
        assertEquals(2, instructions.get(1).toPoint());
        assertEquals(3, instructions.get(2).exitNumber());
    }

    @Test
    void shouldAcceptRouteEndingInsideRoundabout() {
        // Posto logo depois da entrada: a rota termina no anel,
        // antes de qualquer saida, e vem exit_number 0.
        server.expect(requestTo(BASE_URL + "/route")).andRespond(withSuccess("""
                {"info": {"copyrights": ["GraphHopper", "OpenStreetMap contributors"]},
                 "paths": [{"distance": 120.0, "time": 9000,
                   "points": {"type": "LineString", "coordinates": [
                     [-44.2993, -2.53], [-44.2985, -2.53], [-44.2981, -2.5297]]},
                   "instructions": [
                     {"distance": 80.0, "sign": 0, "interval": [0, 1], "time": 6000,
                      "text": "Continue na Avenida Fixture Sul", "street_name": "Avenida Fixture Sul"},
                     {"exit_number": 0, "exited": false, "distance": 40.0, "sign": 6, "interval": [1, 2],
                      "text": "Entre na rotatória", "time": 3000, "street_name": ""},
                     {"distance": 0.0, "sign": 4, "interval": [2, 2],
                      "text": "Destino alcançado!", "time": 0, "street_name": ""}]}]}
                """, MediaType.APPLICATION_JSON));

        RouteInstruction roundabout = adapter.route(ORIGIN, STATION).instructions().get(1);

        assertEquals(Maneuver.ENTER_ROUNDABOUT, roundabout.maneuver());
        assertNull(roundabout.exitNumber());
    }

    @Test
    void shouldRedactRequestBodyInToString() {
        String text = GhRouteRequest.of(
                ORIGIN.latitude(), ORIGIN.longitude(),
                STATION.latitude(), STATION.longitude(),
                "car", "pt_BR"
        ).toString();

        assertFalse(text.contains("2.529877"));
        assertFalse(text.contains("44.299277"));
    }

    @Test
    void shouldClassifyGraphHopperErrorsByFullClassNameAndPoint() {
        assertFailure(error("PointOutOfBoundsException", 0), RouteFailure.ORIGIN_NOT_ROUTABLE);
        assertFailure(error("PointNotFoundException", 0), RouteFailure.ORIGIN_NOT_ROUTABLE);
        assertFailure(error("PointOutOfBoundsException", 1), RouteFailure.DESTINATION_NOT_ROUTABLE);
        assertFailure(error("PointNotFoundException", 1), RouteFailure.DESTINATION_NOT_ROUTABLE);
        assertFailure(error("ConnectionNotFoundException", null), RouteFailure.NO_ROUTE);
        assertFailure(error("MaximumNodesExceededException", null), RouteFailure.NO_ROUTE);

        // Configuracao nossa errada (ex.: perfil inexistente) nao e culpa do usuario.
        assertFailure("""
                {"message": "The requested profile 'x' does not exist",
                 "hints": [{"message": "x", "details": "java.lang.IllegalArgumentException"}]}
                """, RouteFailure.ENGINE_UNAVAILABLE);
        assertFailure("{}", RouteFailure.ENGINE_UNAVAILABLE);
    }

    @Test
    void shouldGiveOriginPrecedenceWhenBothPointsAreBad() {
        assertFailure("""
                {"message": "x", "hints": [
                  {"details": "com.graphhopper.util.exceptions.PointOutOfBoundsException", "point_index": 1},
                  {"details": "com.graphhopper.util.exceptions.PointOutOfBoundsException", "point_index": 0}]}
                """, RouteFailure.ORIGIN_NOT_ROUTABLE);
    }

    @Test
    void shouldTreatServerErrorsAndBadBodiesAsUnavailable() {
        server.expect(requestTo(BASE_URL + "/route")).andRespond(withServerError());
        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> adapter.route(ORIGIN, STATION)));

        server.reset();
        server.expect(requestTo(BASE_URL + "/route")).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> adapter.route(ORIGIN, STATION)));

        server.reset();
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withSuccess("<html>nao e json</html>", MediaType.APPLICATION_JSON));
        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> adapter.route(ORIGIN, STATION)));

        server.reset();
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withSuccess("{\"paths\": []}", MediaType.APPLICATION_JSON));
        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> adapter.route(ORIGIN, STATION)));
    }

    @Test
    void shouldMapIoFailures() {
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withException(new ConnectException("Connection refused")));
        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> adapter.route(ORIGIN, STATION)));

        server.reset();
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withException(new HttpConnectTimeoutException("connect timed out")));
        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> adapter.route(ORIGIN, STATION)));

        server.reset();
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withException(new HttpTimeoutException("request timed out")));
        assertEquals(RouteFailure.ENGINE_TIMEOUT, failureOf(() -> adapter.route(ORIGIN, STATION)));
    }

    @Test
    void shouldNeverPutCoordinatesInExceptionMessages() {
        // A mensagem real do GraphHopper traz as coordenadas.
        server.expect(requestTo(BASE_URL + "/route")).andRespond(withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"message": "Point 0 is out of bounds: -2.529877,-44.299277",
                         "hints": [{"message": "Point 0 is out of bounds: -2.529877,-44.299277",
                                    "details": "com.graphhopper.util.exceptions.PointOutOfBoundsException",
                                    "point_index": 0}]}
                        """));

        RoutingEngineException exception = assertThrows(
                RoutingEngineException.class,
                () -> adapter.route(ORIGIN, STATION)
        );

        assertFalse(exception.getMessage().contains("2.529877"));
        assertFalse(exception.getMessage().contains("44.299277"));
        assertNull(exception.getCause());
    }

    @Test
    void shouldRejectCallsAboveTheConcurrencyLimit() throws Exception {
        GraphHopperRoutingAdapter limited =
                new GraphHopperRoutingAdapter(builder.build(), "car", "pt_BR", 1);

        CountDownLatch inFlight = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        server.expect(once(), requestTo(BASE_URL + "/route")).andRespond(request -> {
            inFlight.countDown();
            await(release);
            return withSuccess(ROUTE_OK, MediaType.APPLICATION_JSON).createResponse(request);
        });

        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            Future<Route> first = executor.submit(() -> limited.route(ORIGIN, STATION));
            assertTrue(inFlight.await(5, TimeUnit.SECONDS));

            // A segunda chamada nem chega ao GraphHopper.
            assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failureOf(() -> limited.route(ORIGIN, STATION)));

            release.countDown();
            assertNotNull(first.get(5, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            executor.shutdownNow();
        }

        // Liberada a vaga, volta a aceitar.
        server.reset();
        server.expect(requestTo(BASE_URL + "/route"))
                .andRespond(withSuccess(ROUTE_OK, MediaType.APPLICATION_JSON));
        assertNotNull(limited.route(ORIGIN, STATION));
    }

    @Test
    void shouldMapEverySign() {
        assertEquals(Maneuver.CONTINUE, GraphHopperMapping.maneuver(0));
        assertEquals(Maneuver.TURN_SLIGHT_LEFT, GraphHopperMapping.maneuver(-1));
        assertEquals(Maneuver.TURN_LEFT, GraphHopperMapping.maneuver(-2));
        assertEquals(Maneuver.TURN_SHARP_LEFT, GraphHopperMapping.maneuver(-3));
        assertEquals(Maneuver.TURN_SLIGHT_RIGHT, GraphHopperMapping.maneuver(1));
        assertEquals(Maneuver.TURN_RIGHT, GraphHopperMapping.maneuver(2));
        assertEquals(Maneuver.TURN_SHARP_RIGHT, GraphHopperMapping.maneuver(3));
        assertEquals(Maneuver.ARRIVE, GraphHopperMapping.maneuver(4));
        assertEquals(Maneuver.VIA_REACHED, GraphHopperMapping.maneuver(5));
        assertEquals(Maneuver.ENTER_ROUNDABOUT, GraphHopperMapping.maneuver(6));
        assertEquals(Maneuver.LEAVE_ROUNDABOUT, GraphHopperMapping.maneuver(-6));
        assertEquals(Maneuver.KEEP_RIGHT, GraphHopperMapping.maneuver(7));
        assertEquals(Maneuver.KEEP_LEFT, GraphHopperMapping.maneuver(-7));
        assertEquals(Maneuver.U_TURN_RIGHT, GraphHopperMapping.maneuver(8));
        assertEquals(Maneuver.U_TURN_LEFT, GraphHopperMapping.maneuver(-8));
        assertEquals(Maneuver.U_TURN, GraphHopperMapping.maneuver(-98));
        assertEquals(Maneuver.FERRY, GraphHopperMapping.maneuver(9));
        assertEquals(Maneuver.UNKNOWN, GraphHopperMapping.maneuver(-99));
        assertEquals(Maneuver.UNKNOWN, GraphHopperMapping.maneuver(42));
        assertEquals(Maneuver.UNKNOWN, GraphHopperMapping.maneuver(null));
    }

    private void assertFailure(String errorBody, RouteFailure expected) {
        server.reset();
        server.expect(requestTo(BASE_URL + "/route")).andRespond(withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(errorBody));

        assertEquals(expected, failureOf(() -> adapter.route(ORIGIN, STATION)), errorBody);
    }

    private static String error(String exceptionType, Integer pointIndex) {
        return """
                {"message": "x", "hints": [{"message": "x",
                  "details": "com.graphhopper.util.exceptions.%s"%s}]}
                """.formatted(
                exceptionType,
                pointIndex == null ? "" : ", \"point_index\": " + pointIndex
        );
    }

    private static RouteFailure failureOf(Runnable call) {
        return assertThrows(RoutingEngineException.class, call::run).failure();
    }

    private static void await(CountDownLatch latch) throws IOException {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IOException("tempo de espera do teste esgotado");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(interrupted);
        }
    }
}
