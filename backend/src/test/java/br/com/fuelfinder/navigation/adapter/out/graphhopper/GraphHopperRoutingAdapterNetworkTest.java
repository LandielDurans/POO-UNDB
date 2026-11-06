package br.com.fuelfinder.navigation.adapter.out.graphhopper;

import br.com.fuelfinder.navigation.adapter.config.NavigationConfiguration;
import br.com.fuelfinder.navigation.application.exception.RouteFailure;
import br.com.fuelfinder.navigation.application.exception.RoutingEngineException;
import br.com.fuelfinder.navigation.application.port.out.RoutingEngine;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * O cliente HTTP real, como a NavigationConfiguration o
 * monta: tempos de espera e falhas de rede de verdade.
 */
class GraphHopperRoutingAdapterNetworkTest {

    private static final Coordinate ORIGIN = new Coordinate(-2.529877, -44.299277);
    private static final Coordinate STATION = new Coordinate(-2.524011, -44.294011);

    @Test
    void shouldReportUnavailableWhenNothingListens() throws IOException {
        RoutingEngine engine = engine("http://localhost:" + closedPort(), Duration.ofSeconds(1));

        RoutingEngineException failure = assertThrows(
                RoutingEngineException.class,
                () -> engine.route(ORIGIN, STATION)
        );

        assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failure.failure());
    }

    @Test
    void shouldReportTimeoutWhenEngineIsTooSlow() throws IOException {
        HttpServer slow = HttpServer.create(new InetSocketAddress("localhost", 0), 0);

        // Demora antes de mandar os cabecalhos.
        slow.createContext("/route", exchange -> {
            try {
                Thread.sleep(3_000);
                exchange.sendResponseHeaders(200, -1);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        slow.start();

        try {
            RoutingEngine engine = engine(
                    "http://localhost:" + slow.getAddress().getPort(),
                    Duration.ofMillis(300)
            );

            long startedAt = System.nanoTime();

            RoutingEngineException failure = assertThrows(
                    RoutingEngineException.class,
                    () -> engine.route(ORIGIN, STATION)
            );

            assertEquals(RouteFailure.ENGINE_TIMEOUT, failure.failure());
            assertTrue(
                    Duration.ofNanos(System.nanoTime() - startedAt).toMillis() < 2_500,
                    "o tempo de leitura deveria cortar a espera"
            );
        } finally {
            slow.stop(0);
        }
    }

    @Test
    void shouldRefuseToStartWithoutAnAbsoluteHttpUrl() {
        for (String baseUrl : List.of("localhost:8989", "", "ftp://graphhopper:8989", "http://fuelfinder_graphhopper:8989")) {
            assertThrows(
                    IllegalStateException.class,
                    () -> engine(baseUrl, Duration.ofSeconds(1)),
                    baseUrl
            );
        }
    }

    @Test
    void shouldReportUnavailableForUnexpectedClientErrors() {
        // Sem a validacao da subida, o cliente da JDK recusa a
        // URL com IllegalArgumentException.
        RestClient client = RestClient.builder()
                .baseUrl("localhost:8989")
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        RoutingEngine engine = new GraphHopperRoutingAdapter(client, "car", "pt_BR", 1);

        for (int call = 0; call < 2; call++) {
            RoutingEngineException failure = assertThrows(
                    RoutingEngineException.class,
                    () -> engine.route(ORIGIN, STATION)
            );

            // A segunda chamada prova que a vaga foi devolvida.
            assertEquals(RouteFailure.ENGINE_UNAVAILABLE, failure.failure());
        }
    }

    private static RoutingEngine engine(String baseUrl, Duration readTimeout) {
        return new NavigationConfiguration().graphHopperRoutingEngine(
                baseUrl, "car", "pt_BR", Duration.ofSeconds(1), readTimeout, 8
        );
    }

    private static int closedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
